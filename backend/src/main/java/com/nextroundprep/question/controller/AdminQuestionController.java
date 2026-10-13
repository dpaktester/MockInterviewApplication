package com.nextroundprep.question.controller;

import com.nextroundprep.common.dto.PageResponse;
import com.nextroundprep.common.dto.PageableFactory;
import com.nextroundprep.question.dto.CoverageReportResponse;
import com.nextroundprep.question.dto.ImportReportResponse;
import com.nextroundprep.question.dto.QuestionRequest;
import com.nextroundprep.question.dto.QuestionResponse;
import com.nextroundprep.question.dto.ReviewDecisionRequest;
import com.nextroundprep.question.entity.Difficulty;
import com.nextroundprep.question.entity.ReviewStatus;
import com.nextroundprep.question.service.QuestionImportService;
import com.nextroundprep.question.service.QuestionService;
import com.nextroundprep.security.AppUserPrincipal;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.io.IOException;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.domain.Sort;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * Administrator-only question bank management: the full search, the approval
 * queue, bulk import, and coverage reporting.
 *
 * <p>Access is enforced by the {@code /api/v1/admin/**} rule in the security
 * filter chain, so no method-level annotation is needed here.
 */
@RestController
@RequestMapping("/api/v1/admin/questions")
@Tag(name = "Question administration", description = "Approval queue, bulk import and coverage")
public class AdminQuestionController {

    private static final Set<String> SORTABLE =
            Set.of("createdAt", "updatedAt", "difficulty", "reviewStatus", "publicRef");

    private final QuestionService questionService;
    private final QuestionImportService importService;

    public AdminQuestionController(
            QuestionService questionService, QuestionImportService importService) {
        this.questionService = questionService;
        this.importService = importService;
    }

    @Operation(summary = "Search the whole bank")
    @GetMapping
    public PageResponse<QuestionResponse> search(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) UUID skillId,
            @RequestParam(required = false) UUID jobFamilyId,
            @RequestParam(required = false) Difficulty difficulty,
            @RequestParam(required = false) ReviewStatus reviewStatus,
            @RequestParam(required = false) UUID authorId,
            @RequestParam(defaultValue = "false") boolean activeOnly,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size,
            @RequestParam(required = false) String[] sort) {
        return PageResponse.from(
                questionService.search(
                        search,
                        skillId,
                        jobFamilyId,
                        difficulty,
                        reviewStatus,
                        authorId,
                        activeOnly,
                        PageableFactory.of(
                                page, size, sort, SORTABLE, Sort.by(Sort.Direction.DESC, "createdAt"))));
    }

    @Operation(summary = "The questions awaiting approval")
    @GetMapping("/pending")
    public PageResponse<QuestionResponse> pending(
            @RequestParam(required = false) Integer page, @RequestParam(required = false) Integer size) {
        return PageResponse.from(
                questionService.search(
                        null,
                        null,
                        null,
                        null,
                        ReviewStatus.PENDING_REVIEW,
                        null,
                        false,
                        PageableFactory.of(
                                page, size, null, SORTABLE, Sort.by(Sort.Direction.ASC, "createdAt"))));
    }

    @Operation(summary = "Create a question as an administrator")
    @PostMapping
    public QuestionResponse create(
            @AuthenticationPrincipal AppUserPrincipal principal,
            @Valid @RequestBody QuestionRequest request) {
        return questionService.create(principal, request);
    }

    @Operation(summary = "Replace any question")
    @PutMapping("/{id}")
    public QuestionResponse update(
            @AuthenticationPrincipal AppUserPrincipal principal,
            @PathVariable UUID id,
            @Valid @RequestBody QuestionRequest request) {
        return questionService.update(principal, id, request);
    }

    @Operation(summary = "Approve a question")
    @PostMapping("/{id}/approve")
    public QuestionResponse approve(
            @AuthenticationPrincipal AppUserPrincipal principal,
            @PathVariable UUID id,
            @RequestBody(required = false) @Valid ReviewDecisionRequest decision) {
        return questionService.approve(principal, id, decision == null ? null : decision.comments());
    }

    @Operation(summary = "Reject a question", description = "A reason is required.")
    @PostMapping("/{id}/reject")
    public QuestionResponse reject(
            @AuthenticationPrincipal AppUserPrincipal principal,
            @PathVariable UUID id,
            @RequestBody(required = false) @Valid ReviewDecisionRequest decision) {
        return questionService.reject(principal, id, decision == null ? null : decision.comments());
    }

    @Operation(
            summary = "Archive a question",
            description = "Retired rather than deleted, because past assessments reference it.")
    @PostMapping("/{id}/archive")
    public QuestionResponse archive(
            @AuthenticationPrincipal AppUserPrincipal principal,
            @PathVariable UUID id,
            @RequestBody(required = false) @Valid ReviewDecisionRequest decision) {
        return questionService.archive(principal, id, decision == null ? null : decision.comments());
    }

    @Operation(
            summary = "Bulk import questions from CSV or JSON",
            description =
                    "Pass dryRun=true to validate the file and receive the identical report without "
                            + "writing anything.")
    @PostMapping(value = "/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ImportReportResponse importQuestions(
            @AuthenticationPrincipal AppUserPrincipal principal,
            @RequestPart("file") MultipartFile file,
            @RequestParam(defaultValue = "false") boolean dryRun)
            throws IOException {
        return importService.importQuestions(
                principal, file.getOriginalFilename(), file.getBytes(), dryRun);
    }

    @Operation(summary = "Recent import batches")
    @GetMapping("/import")
    public List<ImportReportResponse> importBatches() {
        return importService.recentBatches();
    }

    @Operation(summary = "One import batch with its per-row errors")
    @GetMapping("/import/{id}")
    public ImportReportResponse importBatch(@PathVariable UUID id) {
        return importService.getBatch(id);
    }

    @Operation(
            summary = "Approved question counts per skill",
            description = "Shows which skill areas have reached their question target and which have not.")
    @GetMapping("/counts")
    public CoverageReportResponse counts() {
        return questionService.coverage();
    }
}
