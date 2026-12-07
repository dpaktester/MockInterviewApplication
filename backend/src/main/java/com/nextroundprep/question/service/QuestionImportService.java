package com.nextroundprep.question.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nextroundprep.audit.service.AuditService;
import com.nextroundprep.catalog.entity.Skill;
import com.nextroundprep.catalog.repository.SkillRepository;
import com.nextroundprep.common.exception.DuplicateQuestionException;
import com.nextroundprep.common.exception.ForbiddenException;
import com.nextroundprep.common.exception.NotFoundException;
import com.nextroundprep.common.exception.PayloadTooLargeException;
import com.nextroundprep.common.exception.UnsupportedFormatException;
import com.nextroundprep.common.exception.ValidationException;
import com.nextroundprep.question.dto.ImportReportResponse;
import com.nextroundprep.question.dto.QuestionOptionRequest;
import com.nextroundprep.question.dto.QuestionRequest;
import com.nextroundprep.question.entity.Difficulty;
import com.nextroundprep.question.entity.ImportFormat;
import com.nextroundprep.question.entity.ImportStatus;
import com.nextroundprep.question.entity.Question;
import com.nextroundprep.question.entity.QuestionImportBatch;
import com.nextroundprep.question.entity.QuestionImportError;
import com.nextroundprep.question.entity.QuestionType;
import com.nextroundprep.question.entity.ReviewStatus;
import com.nextroundprep.question.repository.QuestionImportBatchRepository;
import com.nextroundprep.question.repository.QuestionRepository;
import com.nextroundprep.security.AppUserPrincipal;
import com.nextroundprep.user.entity.User;
import com.nextroundprep.user.repository.UserRepository;
import java.io.IOException;
import java.io.StringReader;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Bulk question import.
 *
 * <p>One bad row must not discard the other 999, so parsing and validation are
 * per-row and every failure is recorded against the batch rather than thrown.
 * Only a failure that makes the <em>file</em> unusable — an unreadable format,
 * a missing header — aborts the whole import.
 *
 * <p>A dry run performs every check and writes the same report, but persists no
 * questions. That is the intended way to validate a large file before
 * committing it.
 */
@Service
public class QuestionImportService {

    /** Guards against a single upload exhausting heap during parsing. */
    private static final int MAX_ROWS = 5000;

    private static final String COL_TEXT = "questionText";
    private static final String COL_TYPE = "questionType";
    private static final String COL_SKILL = "skillCode";
    private static final String COL_DIFFICULTY = "difficulty";

    private final QuestionRepository questionRepository;
    private final QuestionImportBatchRepository batchRepository;
    private final SkillRepository skillRepository;
    private final UserRepository userRepository;
    private final QuestionService questionService;
    private final QuestionContentHasher contentHasher;
    private final ObjectMapper objectMapper;
    private final AuditService auditService;

    public QuestionImportService(
            QuestionRepository questionRepository,
            QuestionImportBatchRepository batchRepository,
            SkillRepository skillRepository,
            UserRepository userRepository,
            QuestionService questionService,
            QuestionContentHasher contentHasher,
            ObjectMapper objectMapper,
            AuditService auditService) {
        this.questionRepository = questionRepository;
        this.batchRepository = batchRepository;
        this.skillRepository = skillRepository;
        this.userRepository = userRepository;
        this.questionService = questionService;
        this.contentHasher = contentHasher;
        this.objectMapper = objectMapper;
        this.auditService = auditService;
    }

    @Transactional
    public ImportReportResponse importQuestions(
            AppUserPrincipal principal, String filename, byte[] content, boolean dryRun) {

        if (!principal.canAuthorQuestions()) {
            throw new ForbiddenException("This role may not import questions");
        }

        ImportFormat format = detectFormat(filename);
        User uploader = userRepository.getReferenceById(principal.id());
        QuestionImportBatch batch =
                new QuestionImportBatch(safeFilename(filename), format, dryRun, uploader);
        batch.setStatus(ImportStatus.PROCESSING);
        // Persisted up front so each imported question can carry the batch id
        // that explains where it came from.
        batch = batchRepository.save(batch);

        String text = new String(content, StandardCharsets.UTF_8);
        List<ParsedRow> rows =
                format == ImportFormat.CSV ? parseCsv(text) : parseJson(text);

        if (rows.size() > MAX_ROWS) {
            throw new PayloadTooLargeException(
                    "An import may contain at most " + MAX_ROWS + " rows; this file has " + rows.size());
        }

        batch.setTotalRows(rows.size());

        // Duplicates within the uploaded file itself are just as unwanted as
        // duplicates of what is already stored.
        Set<String> hashesInBatch = new HashSet<>();
        int imported = 0;
        int duplicates = 0;
        int failed = 0;

        for (ParsedRow row : rows) {
            if (row.error() != null) {
                failed++;
                addError(batch, row.rowNumber(), "PARSE_FAILED", row.error(), row.field(), row.raw());
                continue;
            }
            try {
                QuestionRequest request = row.request();
                Skill skill = questionService.requireSkill(request.primarySkillId());
                questionService.validate(request);

                String hash = contentHasher.hash(skill.getId(), request.questionText());
                if (!hashesInBatch.add(skill.getId() + ":" + hash)) {
                    duplicates++;
                    addError(
                            batch,
                            row.rowNumber(),
                            "DUPLICATE_QUESTION",
                            "The file contains this question more than once",
                            COL_TEXT,
                            row.raw());
                    continue;
                }
                questionService.rejectDuplicate(skill.getId(), hash, null);

                if (!dryRun) {
                    persist(batch, principal, request, skill, hash);
                }
                imported++;
            } catch (DuplicateQuestionException e) {
                duplicates++;
                addError(batch, row.rowNumber(), "DUPLICATE_QUESTION", e.getMessage(), COL_TEXT, row.raw());
            } catch (ValidationException e) {
                failed++;
                addError(batch, row.rowNumber(), "VALIDATION_FAILED", e.getMessage(), null, row.raw());
            } catch (NotFoundException | com.nextroundprep.common.exception.UnknownReferenceException e) {
                failed++;
                addError(batch, row.rowNumber(), "UNKNOWN_REFERENCE", e.getMessage(), COL_SKILL, row.raw());
            }
        }

        batch.setImportedCount(imported);
        batch.setDuplicateCount(duplicates);
        batch.setFailedCount(failed);
        batch.setCompletedAt(Instant.now());
        batch.setStatus(
                failed == 0 && duplicates == 0
                        ? ImportStatus.COMPLETED
                        : imported == 0 ? ImportStatus.FAILED : ImportStatus.COMPLETED_WITH_ERRORS);

        QuestionImportBatch persisted = batchRepository.save(batch);
        auditService.success(
                "QUESTION_BULK_IMPORT",
                "question_import_batch",
                persisted.getId(),
                Map.of("imported", imported, "duplicates", duplicates, "failed", failed));
        return ImportReportResponse.from(persisted);
    }

    @Transactional(readOnly = true)
    public ImportReportResponse getBatch(UUID id) {
        return ImportReportResponse.from(
                batchRepository
                        .findWithErrorsById(id)
                        .orElseThrow(() -> NotFoundException.of("Import batch")));
    }

    @Transactional(readOnly = true)
    public List<ImportReportResponse> recentBatches() {
        return batchRepository
                .findAllByOrderByCreatedAtDesc(org.springframework.data.domain.PageRequest.of(0, 50))
                .map(ImportReportResponse::from)
                .getContent();
    }

    // --- persistence ------------------------------------------------------

    private void persist(
            QuestionImportBatch batch,
            AppUserPrincipal principal,
            QuestionRequest request,
            Skill skill,
            String hash) {

        Question question =
                new Question(
                        questionService.nextPublicRef(),
                        request.questionText().trim(),
                        request.questionType(),
                        skill);
        questionService.apply(
                question, request, skill, contentHasher.normalize(request.questionText()), hash);

        User author = userRepository.getReferenceById(principal.id());
        question.setAuthor(author);
        question.setCreatedByUserId(principal.id());
        question.setImportBatchId(batch.getId());

        // An import is bulk authoring, so it obeys the same rule as the single
        // create path: only an administrator's content is live immediately.
        if (principal.isAdmin()) {
            question.setReviewStatus(ReviewStatus.APPROVED);
            question.setApprovedBy(author);
            question.setApprovedAt(Instant.now());
        } else {
            question.setReviewStatus(ReviewStatus.PENDING_REVIEW);
        }

        questionRepository.save(question);
    }

    private void addError(
            QuestionImportBatch batch,
            int rowNumber,
            String code,
            String message,
            String field,
            String raw) {
        QuestionImportError error =
                new QuestionImportError(batch, rowNumber, code, truncate(message, 2000));
        error.setFieldName(field);
        error.setRawRow(truncate(raw, 4000));
        batch.addError(error);
    }

    // --- parsing ----------------------------------------------------------

    private ImportFormat detectFormat(String filename) {
        String lower = filename == null ? "" : filename.toLowerCase(Locale.ROOT);
        if (lower.endsWith(".csv")) {
            return ImportFormat.CSV;
        }
        if (lower.endsWith(".json")) {
            return ImportFormat.JSON;
        }
        throw new UnsupportedFormatException("Only .csv and .json imports are supported");
    }

    private List<ParsedRow> parseCsv(String text) {
        List<ParsedRow> rows = new ArrayList<>();
        CSVFormat format =
                CSVFormat.DEFAULT
                        .builder()
                        .setHeader()
                        .setSkipHeaderRecord(true)
                        .setIgnoreSurroundingSpaces(true)
                        .setIgnoreEmptyLines(true)
                        .setTrim(true)
                        .build();

        try (CSVParser parser = CSVParser.parse(new StringReader(text), format)) {
            if (!parser.getHeaderMap().containsKey(COL_TEXT)) {
                throw new ValidationException(
                        "The CSV header must contain a " + COL_TEXT + " column");
            }
            for (CSVRecord record : parser) {
                int rowNumber = (int) record.getRecordNumber();
                String raw = record.toString();
                try {
                    rows.add(new ParsedRow(rowNumber, toRequest(record), null, null, raw));
                } catch (RuntimeException e) {
                    rows.add(new ParsedRow(rowNumber, null, e.getMessage(), null, raw));
                }
            }
        } catch (IOException e) {
            throw new ValidationException("The CSV file could not be read: " + e.getMessage());
        }
        return rows;
    }

    private QuestionRequest toRequest(CSVRecord record) {
        QuestionType type = enumValue(QuestionType.class, get(record, COL_TYPE), QuestionType.MCQ_SINGLE);
        List<QuestionOptionRequest> options = new ArrayList<>();
        if (type.isChoiceBased()) {
            Set<String> correct =
                    new HashSet<>(
                            Arrays.stream(splitList(get(record, "correctOptions")).toArray(String[]::new))
                                    .map(value -> value.toUpperCase(Locale.ROOT))
                                    .toList());
            int order = 0;
            for (char label = 'A'; label <= 'F'; label++) {
                String value = get(record, "option" + label);
                if (value == null || value.isBlank()) {
                    continue;
                }
                options.add(
                        new QuestionOptionRequest(
                                String.valueOf(label),
                                value,
                                correct.contains(String.valueOf(label)),
                                null,
                                order++));
            }
        }

        return new QuestionRequest(
                require(record, COL_TEXT),
                type,
                resolveSkillId(require(record, COL_SKILL)),
                null,
                get(record, "topic"),
                get(record, "subtopic"),
                intValue(get(record, "minExperienceMonths"), 0),
                nullableInt(get(record, "maxExperienceMonths")),
                get(record, "seniorityBand"),
                enumValue(Difficulty.class, get(record, COL_DIFFICULTY), Difficulty.MEDIUM),
                get(record, "expectedAnswer"),
                get(record, "rubricJson"),
                get(record, "explanation"),
                decimal(get(record, "maxScore")),
                decimal(get(record, "weight")),
                nullableInt(get(record, "estimatedTimeSeconds")),
                get(record, "source"),
                Boolean.parseBoolean(get(record, "aiGenerated")),
                options,
                splitList(get(record, "tags")),
                splitList(get(record, "prerequisites")),
                List.of());
    }

    private List<ParsedRow> parseJson(String text) {
        JsonNode root;
        try {
            root = objectMapper.readTree(text);
        } catch (IOException e) {
            throw new ValidationException("The JSON file could not be parsed: " + e.getMessage());
        }
        JsonNode array = root.isArray() ? root : root.path("questions");
        if (!array.isArray()) {
            throw new ValidationException(
                    "The JSON import must be an array, or an object with a 'questions' array");
        }

        List<ParsedRow> rows = new ArrayList<>();
        int rowNumber = 0;
        for (JsonNode node : array) {
            rowNumber++;
            String raw = node.toString();
            try {
                rows.add(new ParsedRow(rowNumber, toRequest(node), null, null, raw));
            } catch (RuntimeException e) {
                rows.add(new ParsedRow(rowNumber, null, e.getMessage(), null, raw));
            }
        }
        return rows;
    }

    private QuestionRequest toRequest(JsonNode node) {
        // A JSON row may address its skill either by id or by the friendlier
        // code, because files are usually hand-written or exported elsewhere.
        UUID skillId;
        if (node.hasNonNull("primarySkillId")) {
            skillId = UUID.fromString(node.get("primarySkillId").asText());
        } else if (node.hasNonNull(COL_SKILL)) {
            skillId = resolveSkillId(node.get(COL_SKILL).asText());
        } else {
            throw new ValidationException("Each question needs a primarySkillId or a skillCode");
        }

        List<QuestionOptionRequest> options = new ArrayList<>();
        JsonNode optionsNode = node.path("options");
        int order = 0;
        if (optionsNode.isArray()) {
            for (JsonNode option : optionsNode) {
                options.add(
                        new QuestionOptionRequest(
                                text(option, "label", String.valueOf((char) ('A' + order))),
                                text(option, "text", null),
                                option.path("correct").asBoolean(false),
                                text(option, "explanation", null),
                                order));
                order++;
            }
        }

        return new QuestionRequest(
                text(node, COL_TEXT, null),
                enumValue(QuestionType.class, text(node, COL_TYPE, null), QuestionType.MCQ_SINGLE),
                skillId,
                null,
                text(node, "topic", null),
                text(node, "subtopic", null),
                node.path("minExperienceMonths").asInt(0),
                node.hasNonNull("maxExperienceMonths") ? node.get("maxExperienceMonths").asInt() : null,
                text(node, "seniorityBand", null),
                enumValue(Difficulty.class, text(node, COL_DIFFICULTY, null), Difficulty.MEDIUM),
                text(node, "expectedAnswer", null),
                node.hasNonNull("rubric") ? node.get("rubric").toString() : text(node, "rubricJson", null),
                text(node, "explanation", null),
                decimal(text(node, "maxScore", null)),
                decimal(text(node, "weight", null)),
                node.hasNonNull("estimatedTimeSeconds") ? node.get("estimatedTimeSeconds").asInt() : null,
                text(node, "source", null),
                node.path("aiGenerated").asBoolean(false),
                options,
                stringList(node.path("tags")),
                stringList(node.path("prerequisites")),
                List.of());
    }

    private UUID resolveSkillId(String code) {
        return skillRepository
                .findByCode(code)
                .map(Skill::getId)
                .orElseThrow(
                        () ->
                                new com.nextroundprep.common.exception.UnknownReferenceException(
                                        "No skill has the code '" + code + "'"));
    }

    // --- small conversions -------------------------------------------------

    private static String get(CSVRecord record, String column) {
        if (!record.isMapped(column)) {
            return null;
        }
        String value = record.get(column);
        return value == null || value.isBlank() ? null : value.trim();
    }

    private static String require(CSVRecord record, String column) {
        String value = get(record, column);
        if (value == null) {
            throw new ValidationException("Column '" + column + "' is required");
        }
        return value;
    }

    private static String text(JsonNode node, String field, String fallback) {
        return node.hasNonNull(field) && !node.get(field).asText().isBlank()
                ? node.get(field).asText().trim()
                : fallback;
    }

    private static List<String> stringList(JsonNode node) {
        if (!node.isArray()) {
            return List.of();
        }
        List<String> values = new ArrayList<>();
        node.forEach(child -> values.add(child.asText()));
        return values;
    }

    private static List<String> splitList(String value) {
        if (value == null || value.isBlank()) {
            return List.of();
        }
        return Arrays.stream(value.split("[|;,]"))
                .map(String::trim)
                .filter(part -> !part.isEmpty())
                .toList();
    }

    private static <E extends Enum<E>> E enumValue(Class<E> type, String value, E fallback) {
        if (value == null || value.isBlank()) {
            return fallback;
        }
        String normalized = value.trim().toUpperCase(Locale.ROOT).replace('-', '_').replace(' ', '_');
        try {
            return Enum.valueOf(type, normalized);
        } catch (IllegalArgumentException e) {
            throw new ValidationException(
                    "'" + value + "' is not a valid " + type.getSimpleName());
        }
    }

    private static int intValue(String value, int fallback) {
        Integer parsed = nullableInt(value);
        return parsed == null ? fallback : parsed;
    }

    private static Integer nullableInt(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return Integer.valueOf(value.trim());
        } catch (NumberFormatException e) {
            throw new ValidationException("'" + value + "' is not a whole number");
        }
    }

    private static BigDecimal decimal(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return new BigDecimal(value.trim());
        } catch (NumberFormatException e) {
            throw new ValidationException("'" + value + "' is not a number");
        }
    }

    private static String safeFilename(String filename) {
        if (filename == null || filename.isBlank()) {
            return "upload";
        }
        String base = filename.replaceAll(".*[/\\\\]", "");
        return truncate(base, 300);
    }

    private static String truncate(String value, int max) {
        if (value == null) {
            return null;
        }
        return value.length() <= max ? value : value.substring(0, max);
    }

    /** One row of the upload: either a parsed request or the reason it failed. */
    private record ParsedRow(
            int rowNumber, QuestionRequest request, String error, String field, String raw) {}
}
