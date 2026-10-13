package com.nextroundprep.question.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nextroundprep.audit.service.AuditService;
import com.nextroundprep.catalog.entity.JobFamily;
import com.nextroundprep.catalog.entity.Skill;
import com.nextroundprep.catalog.repository.JobFamilyRepository;
import com.nextroundprep.catalog.repository.SkillRepository;
import com.nextroundprep.common.exception.ConflictException;
import com.nextroundprep.common.exception.DuplicateQuestionException;
import com.nextroundprep.common.exception.ForbiddenException;
import com.nextroundprep.common.exception.NotFoundException;
import com.nextroundprep.common.exception.UnknownReferenceException;
import com.nextroundprep.common.exception.ValidationException;
import com.nextroundprep.question.dto.CandidateQuestionView;
import com.nextroundprep.question.dto.CoverageReportResponse;
import com.nextroundprep.question.dto.QuestionOptionRequest;
import com.nextroundprep.question.dto.QuestionRequest;
import com.nextroundprep.question.dto.QuestionResponse;
import com.nextroundprep.question.dto.ReviewRecordResponse;
import com.nextroundprep.question.dto.SkillCoverageResponse;
import com.nextroundprep.question.entity.Difficulty;
import com.nextroundprep.question.entity.Question;
import com.nextroundprep.question.entity.QuestionOption;
import com.nextroundprep.question.entity.QuestionReviewRecord;
import com.nextroundprep.question.entity.QuestionSkill;
import com.nextroundprep.question.entity.QuestionType;
import com.nextroundprep.question.entity.QuestionVersion;
import com.nextroundprep.question.entity.ReviewAction;
import com.nextroundprep.question.entity.ReviewStatus;
import com.nextroundprep.question.repository.QuestionRepository;
import com.nextroundprep.question.repository.QuestionReviewRecordRepository;
import com.nextroundprep.question.repository.QuestionVersionRepository;
import com.nextroundprep.security.AppUserPrincipal;
import com.nextroundprep.user.entity.RoleCode;
import com.nextroundprep.user.entity.User;
import com.nextroundprep.user.repository.UserRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Question bank authoring, review and reporting.
 *
 * <p>Two rules dominate this class.
 *
 * <ol>
 *   <li><b>Who may author.</b> Candidates and administrators may create
 *       questions; the recruiter/interviewer role may not. A candidate's
 *       question always enters the approval queue and can never be
 *       self-approved.
 *   <li><b>What a candidate may read.</b> Answer-key material never leaves
 *       this service towards a candidate; the candidate path returns a
 *       different type that has nowhere to put it.
 * </ol>
 */
@Service
public class QuestionService {

    private final QuestionRepository questionRepository;
    private final QuestionVersionRepository versionRepository;
    private final QuestionReviewRecordRepository reviewRecordRepository;
    private final SkillRepository skillRepository;
    private final JobFamilyRepository jobFamilyRepository;
    private final UserRepository userRepository;
    private final QuestionContentHasher contentHasher;
    private final ObjectMapper objectMapper;
    private final AuditService auditService;

    public QuestionService(
            QuestionRepository questionRepository,
            QuestionVersionRepository versionRepository,
            QuestionReviewRecordRepository reviewRecordRepository,
            SkillRepository skillRepository,
            JobFamilyRepository jobFamilyRepository,
            UserRepository userRepository,
            QuestionContentHasher contentHasher,
            ObjectMapper objectMapper,
            AuditService auditService) {
        this.questionRepository = questionRepository;
        this.versionRepository = versionRepository;
        this.reviewRecordRepository = reviewRecordRepository;
        this.skillRepository = skillRepository;
        this.jobFamilyRepository = jobFamilyRepository;
        this.userRepository = userRepository;
        this.contentHasher = contentHasher;
        this.objectMapper = objectMapper;
        this.auditService = auditService;
    }

    // --- authoring --------------------------------------------------------

    /**
     * Creates a question on behalf of the caller.
     *
     * <p>An administrator's question is approved on the spot; anyone else's
     * starts as a draft they must submit for review.
     */
    @Transactional
    public QuestionResponse create(AppUserPrincipal principal, QuestionRequest request) {
        requireAuthoringPermission(principal);

        Skill skill = requireSkill(request.primarySkillId());
        validate(request);

        String normalized = contentHasher.normalize(request.questionText());
        String hash = contentHasher.hash(skill.getId(), request.questionText());
        rejectDuplicate(skill.getId(), hash, null);

        Question question =
                new Question(nextPublicRef(), request.questionText().trim(), request.questionType(), skill);
        apply(question, request, skill, normalized, hash);

        User author = userRepository.getReferenceById(principal.id());
        question.setAuthor(author);
        question.setCreatedByUserId(principal.id());

        boolean publishDirectly = principal.isAdmin();
        question.setReviewStatus(publishDirectly ? ReviewStatus.APPROVED : ReviewStatus.DRAFT);
        if (publishDirectly) {
            question.setApprovedBy(author);
            question.setApprovedAt(Instant.now());
        }

        Question saved = questionRepository.save(question);
        recordReview(
                saved,
                author,
                publishDirectly ? ReviewAction.APPROVED : ReviewAction.EDITED,
                ReviewStatus.DRAFT,
                saved.getReviewStatus(),
                publishDirectly ? "Published directly by an administrator" : "Created");
        snapshot(saved, principal.id(), "Initial version");
        return QuestionResponse.from(saved);
    }

    /** Replaces a question's content, bumping its version and snapshotting the previous state. */
    @Transactional
    public QuestionResponse update(AppUserPrincipal principal, UUID id, QuestionRequest request) {
        requireAuthoringPermission(principal);
        Question question = requireQuestion(id);
        requireEditPermission(principal, question);

        Skill skill = requireSkill(request.primarySkillId());
        validate(request);

        String normalized = contentHasher.normalize(request.questionText());
        String hash = contentHasher.hash(skill.getId(), request.questionText());
        rejectDuplicate(skill.getId(), hash, question.getId());

        // Snapshot before mutating: the version row has to describe what the
        // question was, not what it is about to become.
        snapshot(question, principal.id(), "Edited");

        question.setQuestionText(request.questionText().trim());
        question.setQuestionType(request.questionType());
        question.setPrimarySkill(skill);
        apply(question, request, skill, normalized, hash);
        question.setVersion(question.getVersion() + 1);

        // An edit invalidates a prior approval: the approved text is no longer
        // the text on file.
        if (question.getReviewStatus() == ReviewStatus.APPROVED && !principal.isAdmin()) {
            transition(
                    question,
                    userRepository.getReferenceById(principal.id()),
                    ReviewAction.EDITED,
                    ReviewStatus.PENDING_REVIEW,
                    "Re-queued for review after an edit");
        }

        return QuestionResponse.from(questionRepository.save(question));
    }

    /** Moves a draft or rejected question into the review queue. */
    @Transactional
    public QuestionResponse submitForReview(AppUserPrincipal principal, UUID id) {
        Question question = requireQuestion(id);
        requireEditPermission(principal, question);

        if (question.getReviewStatus() == ReviewStatus.PENDING_REVIEW) {
            throw new ConflictException("The question is already awaiting review");
        }
        if (question.getReviewStatus() == ReviewStatus.APPROVED) {
            throw new ConflictException("The question is already approved");
        }

        transition(
                question,
                userRepository.getReferenceById(principal.id()),
                ReviewAction.SUBMITTED,
                ReviewStatus.PENDING_REVIEW,
                "Submitted for review");
        return QuestionResponse.from(questionRepository.save(question));
    }

    // --- review -----------------------------------------------------------

    /** Approves a question. Administrators only; an author cannot approve their own work. */
    @Transactional
    public QuestionResponse approve(AppUserPrincipal principal, UUID id, String comments) {
        Question question = requireQuestion(id);
        if (question.getReviewStatus() == ReviewStatus.APPROVED) {
            throw new ConflictException("The question is already approved");
        }
        if (question.getReviewStatus() == ReviewStatus.ARCHIVED) {
            throw new ConflictException("An archived question cannot be approved");
        }

        User reviewer = userRepository.getReferenceById(principal.id());
        transition(question, reviewer, ReviewAction.APPROVED, ReviewStatus.APPROVED, comments);
        question.setApprovedBy(reviewer);
        question.setApprovedAt(Instant.now());
        question.setRejectionReason(null);
        auditService.success("QUESTION_APPROVED", "question", question.getId());
        return QuestionResponse.from(questionRepository.save(question));
    }

    /** Rejects a question with a mandatory reason. */
    @Transactional
    public QuestionResponse reject(AppUserPrincipal principal, UUID id, String comments) {
        if (comments == null || comments.isBlank()) {
            throw ValidationException.field("comments", "A rejection must say why");
        }
        Question question = requireQuestion(id);
        if (question.getReviewStatus() == ReviewStatus.ARCHIVED) {
            throw new ConflictException("An archived question cannot be rejected");
        }

        User reviewer = userRepository.getReferenceById(principal.id());
        transition(question, reviewer, ReviewAction.REJECTED, ReviewStatus.REJECTED, comments);
        question.setRejectionReason(comments.trim());
        question.setApprovedBy(null);
        question.setApprovedAt(null);
        auditService.success("QUESTION_REJECTED", "question", question.getId());
        return QuestionResponse.from(questionRepository.save(question));
    }

    /**
     * Retires a question.
     *
     * <p>Archived rather than deleted: historical assessments reference the
     * question, and the duplicate index excludes archived rows so the wording
     * can be reused later.
     */
    @Transactional
    public QuestionResponse archive(AppUserPrincipal principal, UUID id, String comments) {
        Question question = requireQuestion(id);
        if (question.getArchivedAt() != null) {
            return QuestionResponse.from(question);
        }
        User reviewer = userRepository.getReferenceById(principal.id());
        transition(question, reviewer, ReviewAction.ARCHIVED, ReviewStatus.ARCHIVED, comments);
        question.setActive(false);
        question.setArchivedAt(Instant.now());
        auditService.success("QUESTION_ARCHIVED", "question", question.getId());
        return QuestionResponse.from(questionRepository.save(question));
    }

    // --- reads ------------------------------------------------------------

    /** The full question including answer key. Administrators and the author only. */
    @Transactional(readOnly = true)
    public QuestionResponse getForAuthor(AppUserPrincipal principal, UUID id) {
        Question question = requireQuestion(id);
        requireReadPermission(principal, question);
        return QuestionResponse.from(question);
    }

    /**
     * The candidate-safe view.
     *
     * <p>Only approved, active questions exist as far as a candidate is
     * concerned; anything else is a 404 rather than a 403, so the bank's
     * unpublished contents are not enumerable.
     */
    @Transactional(readOnly = true)
    public CandidateQuestionView getForCandidate(UUID id) {
        Question question =
                questionRepository.findDetailById(id).orElseThrow(() -> NotFoundException.of("Question"));
        if (!question.isServable()) {
            throw NotFoundException.of("Question");
        }
        return CandidateQuestionView.from(question);
    }

    @Transactional(readOnly = true)
    public Page<QuestionResponse> search(
            String search,
            UUID skillId,
            UUID jobFamilyId,
            Difficulty difficulty,
            ReviewStatus reviewStatus,
            UUID authorId,
            boolean activeOnly,
            Pageable pageable) {
        return questionRepository
                .search(
                        blankToNull(search),
                        skillId,
                        jobFamilyId,
                        difficulty,
                        reviewStatus,
                        authorId,
                        activeOnly,
                        pageable)
                .map(QuestionResponse::summary);
    }

    @Transactional(readOnly = true)
    public List<ReviewRecordResponse> reviewHistory(AppUserPrincipal principal, UUID id) {
        Question question = requireQuestion(id);
        requireReadPermission(principal, question);
        return reviewRecordRepository.findByQuestionIdOrderByCreatedAtAsc(id).stream()
                .map(ReviewRecordResponse::from)
                .toList();
    }

    /** Approved question counts per skill against each skill's own target. */
    @Transactional(readOnly = true)
    public CoverageReportResponse coverage() {
        Map<UUID, Map<String, Long>> bySkill = new HashMap<>();
        Map<UUID, Long> totals = new HashMap<>();
        for (QuestionRepository.CoverageRow row : questionRepository.countApprovedBySkillAndDifficulty()) {
            bySkill
                    .computeIfAbsent(row.getSkillId(), key -> new LinkedHashMap<>())
                    .merge(row.getDifficulty().name(), row.getTotal(), Long::sum);
            totals.merge(row.getSkillId(), row.getTotal(), Long::sum);
        }

        List<SkillCoverageResponse> skills = new ArrayList<>();
        long totalApproved = 0;
        long totalTarget = 0;
        int meetingTarget = 0;

        for (Skill skill : skillRepository.findAllActiveWithCategory()) {
            long approved = totals.getOrDefault(skill.getId(), 0L);
            int target = skill.getTargetQuestionCount();
            boolean met = target > 0 && approved >= target;
            totalApproved += approved;
            totalTarget += target;
            if (met) {
                meetingTarget++;
            }
            skills.add(
                    new SkillCoverageResponse(
                            skill.getId(),
                            skill.getCode(),
                            skill.getName(),
                            skill.getCategory().getName(),
                            approved,
                            target,
                            Math.max(0, target - approved),
                            target == 0 ? 100 : (int) Math.min(100, approved * 100 / target),
                            met,
                            bySkill.getOrDefault(skill.getId(), Map.of())));
        }

        // Thinnest coverage first: this report exists to find the gaps.
        skills.sort(Comparator.comparingInt(SkillCoverageResponse::percentOfTarget));

        return new CoverageReportResponse(
                totalApproved,
                questionRepository.countByReviewStatus(ReviewStatus.PENDING_REVIEW),
                totalTarget,
                meetingTarget,
                skills.size(),
                skills);
    }

    // --- shared helpers used by the importer ------------------------------

    /** Applies the request onto an entity, replacing all child collections. */
    void apply(Question question, QuestionRequest request, Skill skill, String normalized, String hash) {
        question.setPrimarySkill(skill);
        question.setJobFamily(resolveJobFamily(request.jobFamilyId()));
        question.setTopic(trimToNull(request.topic()));
        question.setSubtopic(trimToNull(request.subtopic()));
        question.setMinExperienceMonths(request.minExperienceMonths());
        question.setMaxExperienceMonths(request.maxExperienceMonths());
        question.setSeniorityBand(trimToNull(request.seniorityBand()));
        question.setDifficulty(request.difficulty());
        question.setExpectedAnswer(trimToNull(request.expectedAnswer()));
        question.setRubricJson(trimToNull(request.rubricJson()));
        question.setExplanation(trimToNull(request.explanation()));
        question.setMaxScore(request.maxScore() == null ? BigDecimal.ONE : request.maxScore());
        question.setWeight(request.weight() == null ? BigDecimal.ONE : request.weight());
        question.setEstimatedTimeSeconds(
                request.estimatedTimeSeconds() == null ? 90 : request.estimatedTimeSeconds());
        question.setSource(trimToNull(request.source()));
        question.setAiGenerated(request.aiGenerated());
        question.setNormalizedText(normalized);
        question.setContentHash(hash);

        question.clearOptions();
        if (request.options() != null) {
            int order = 0;
            for (QuestionOptionRequest option : request.options()) {
                QuestionOption entity =
                        new QuestionOption(
                                question, option.label().trim(), option.text().trim(), option.correct());
                entity.setExplanation(trimToNull(option.explanation()));
                entity.setDisplayOrder(option.displayOrder() == null ? order : option.displayOrder());
                question.addOption(entity);
                order++;
            }
        }

        question.clearTags();
        if (request.tags() != null) {
            for (String tag : new LinkedHashSet<>(request.tags().stream().map(QuestionService::normaliseTag).toList())) {
                if (tag != null) {
                    question.addTag(tag);
                }
            }
        }

        question.clearPrerequisites();
        if (request.prerequisites() != null) {
            for (String prerequisite : new LinkedHashSet<>(request.prerequisites())) {
                String trimmed = trimToNull(prerequisite);
                if (trimmed != null) {
                    question.addPrerequisite(trimmed);
                }
            }
        }

        question.clearSecondarySkills();
        if (request.secondarySkillIds() != null) {
            for (UUID secondaryId : new LinkedHashSet<>(request.secondarySkillIds())) {
                if (secondaryId.equals(skill.getId())) {
                    // Listing the primary skill again would double-count it in
                    // coverage reporting.
                    continue;
                }
                question.addSecondarySkill(
                        new QuestionSkill(question, requireSkill(secondaryId), BigDecimal.ONE));
            }
        }
    }

    /** Structural validation that bean validation cannot express. */
    void validate(QuestionRequest request) {
        if (request.maxExperienceMonths() != null
                && request.maxExperienceMonths() < request.minExperienceMonths()) {
            throw ValidationException.field(
                    "maxExperienceMonths", "must be greater than or equal to minExperienceMonths");
        }

        QuestionType type = request.questionType();
        List<QuestionOptionRequest> options = request.options() == null ? List.of() : request.options();

        if (type.isChoiceBased()) {
            if (options.size() < 2) {
                throw ValidationException.field("options", "A choice question needs at least two options");
            }
            long correct = options.stream().filter(QuestionOptionRequest::correct).count();
            if (correct == 0) {
                throw ValidationException.field("options", "At least one option must be correct");
            }
            if (type.isSingleChoice() && correct > 1) {
                throw ValidationException.field(
                        "options", "A single-answer question may have only one correct option");
            }
            if (type == QuestionType.TRUE_FALSE && options.size() != 2) {
                throw ValidationException.field("options", "A true/false question needs exactly two options");
            }
            Set<String> labels = new LinkedHashSet<>();
            for (QuestionOptionRequest option : options) {
                if (!labels.add(option.label().trim().toUpperCase(Locale.ROOT))) {
                    throw ValidationException.field("options", "Duplicate option label " + option.label());
                }
            }
        } else if (!options.isEmpty()) {
            throw ValidationException.field(
                    "options", "Only choice-based questions may carry answer options");
        }

        // A free-text question with neither a model answer nor a rubric cannot
        // be graded by anyone, automatically or manually.
        if (type.isFreeText()
                && blankToNull(request.expectedAnswer()) == null
                && blankToNull(request.rubricJson()) == null) {
            throw ValidationException.field(
                    "expectedAnswer", "A free-text question needs an expected answer or a rubric");
        }

        if (blankToNull(request.rubricJson()) != null) {
            try {
                objectMapper.readTree(request.rubricJson());
            } catch (JsonProcessingException e) {
                throw ValidationException.field("rubricJson", "must be valid JSON");
            }
        }
    }

    /** Fails when an equivalent question already exists for the same skill. */
    void rejectDuplicate(UUID skillId, String hash, UUID excludeQuestionId) {
        List<Question> duplicates = questionRepository.findActiveDuplicates(skillId, hash);
        for (Question duplicate : duplicates) {
            if (!duplicate.getId().equals(excludeQuestionId)) {
                throw new DuplicateQuestionException(
                        "An equivalent question already exists for this skill: " + duplicate.getPublicRef(),
                        hash);
            }
        }
    }

    Skill requireSkill(UUID id) {
        return skillRepository
                .findById(id)
                .orElseThrow(() -> new UnknownReferenceException("Skill " + id + " does not exist"));
    }

    JobFamily resolveJobFamily(UUID id) {
        if (id == null) {
            return null;
        }
        return jobFamilyRepository
                .findById(id)
                .orElseThrow(() -> new UnknownReferenceException("Job family " + id + " does not exist"));
    }

    /**
     * A short, collision-checked public reference.
     *
     * <p>Random rather than sequential so the reference does not leak how many
     * questions the bank holds.
     */
    String nextPublicRef() {
        for (int attempt = 0; attempt < 10; attempt++) {
            String candidate = "Q-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT);
            if (!questionRepository.existsByPublicRef(candidate)) {
                return candidate;
            }
        }
        throw new IllegalStateException("Could not allocate a unique question reference");
    }

    void snapshot(Question question, UUID userId, String changeSummary) {
        try {
            QuestionVersion version =
                    new QuestionVersion(
                            question,
                            question.getVersion(),
                            objectMapper.writeValueAsString(QuestionResponse.from(question)));
            version.setChangeSummary(changeSummary);
            version.setCreatedByUserId(userId);
            versionRepository.save(version);
        } catch (JsonProcessingException e) {
            // Losing the audit snapshot silently would be worse than failing
            // the write that caused it.
            throw new IllegalStateException("Could not serialise the question snapshot", e);
        }
    }

    private void transition(
            Question question,
            User actor,
            ReviewAction action,
            ReviewStatus newStatus,
            String comments) {
        ReviewStatus previous = question.getReviewStatus();
        question.setReviewStatus(newStatus);
        recordReview(question, actor, action, previous, newStatus, comments);
    }

    private void recordReview(
            Question question,
            User actor,
            ReviewAction action,
            ReviewStatus previous,
            ReviewStatus next,
            String comments) {
        QuestionReviewRecord record =
                new QuestionReviewRecord(question, actor, action, previous, next);
        record.setComments(trimToNull(comments));
        reviewRecordRepository.save(record);
    }

    // --- permissions ------------------------------------------------------

    /**
     * The specification's authoring rule.
     *
     * <p>A recruiter/interviewer is refused even though they are otherwise a
     * privileged user: an interviewer who writes the questions they will later
     * grade can steer the bank toward their own candidates.
     */
    private void requireAuthoringPermission(AppUserPrincipal principal) {
        if (!principal.canAuthorQuestions()) {
            throw new ForbiddenException(
                    "The "
                            + RoleCode.ROLE_RECRUITER.shortName().toLowerCase(Locale.ROOT)
                            + " role may not author questions");
        }
    }

    private void requireEditPermission(AppUserPrincipal principal, Question question) {
        if (principal.isAdmin()) {
            return;
        }
        boolean isAuthor =
                question.getAuthor() != null && question.getAuthor().getId().equals(principal.id());
        if (!isAuthor) {
            // 404, not 403: a non-author has no business learning that this id
            // resolves to anything.
            throw NotFoundException.of("Question");
        }
        if (!question.getReviewStatus().isEditableByAuthor()) {
            throw new ConflictException(
                    "A question awaiting review or already approved can only be changed by an administrator");
        }
    }

    private void requireReadPermission(AppUserPrincipal principal, Question question) {
        if (principal.isAdmin()) {
            return;
        }
        boolean isAuthor =
                question.getAuthor() != null && question.getAuthor().getId().equals(principal.id());
        if (!isAuthor) {
            throw NotFoundException.of("Question");
        }
    }

    private Question requireQuestion(UUID id) {
        return questionRepository.findDetailById(id).orElseThrow(() -> NotFoundException.of("Question"));
    }

    private static String normaliseTag(String tag) {
        String trimmed = trimToNull(tag);
        return trimmed == null ? null : trimmed.toLowerCase(Locale.ROOT);
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private static String blankToNull(String value) {
        return trimToNull(value);
    }
}