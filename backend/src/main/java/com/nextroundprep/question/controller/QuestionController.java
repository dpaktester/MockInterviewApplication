package com.nextroundprep.question.controller;

import com.nextroundprep.common.dto.PageResponse;
import com.nextroundprep.common.dto.PageableFactory;
import com.nextroundprep.question.dto.CandidateQuestionView;
import com.nextroundprep.question.dto.QuestionRequest;
import com.nextroundprep.question.dto.QuestionResponse;
import com.nextroundprep.question.dto.ReviewRecordResponse;
import com.nextroundprep.question.entity.Difficulty;
import com.nextroundprep.question.entity.ReviewStatus;
import com.nextroundprep.question.service.QuestionService;
import com.nextroundprep.security.AppUserPrincipal;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Question authoring and reading for ordinary authenticated users.
 *
 * <p>Deliberately <em>not</em> under {@code /api/v1/admin}: the specification
 * requires that anyone except the interviewer may add questions, and the admin
 * path is restricted to administrators at the filter chain. The role rule is
 * enforced inside {@link QuestionService} so it cannot be bypassed by reaching
 * the service another way.
 */
@RestController
@RequestMapping("/api/v1/questions")
@Tag(name = "Questions", description = "Authoring and reading bank questions")
public class QuestionController {

    private static final Set<String> SORTABLE =
            Set.of("createdAt", "updatedAt", "difficulty", "reviewStatus", "publicRef");

    private final QuestionService questionService;

    public QuestionController(QuestionService questionService) {
        this.questionService = questionService;
    }

    @Operation(
            summary = "Create a question",
            description =
                    "Candidates and administrators only. A candidate's question is created as a draft "
                            + "and must be submitted for approval; an administrator's is published immediately.")
    @PostMapping
    public ResponseEntity<QuestionResponse> create(
            @AuthenticationPrincipal AppUserPrincipal principal,
            @Valid @RequestBody QuestionRequest request) {
        QuestionResponse created = questionService.create(principal, request);
        return ResponseEntity.created(URI.create("/api/v1/questions/" + created.id())).body(created);
    }

    @Operation(summary = "Replace a question you authored")
    @PutMapping("/{id}")
    public QuestionResponse update(
            @AuthenticationPrincipal AppUserPrincipal principal,
            @PathVariable UUID id,
            @Valid @RequestBody QuestionRequest request) {
        return questionService.update(principal, id, request);
    }

    @Operation(summary = "Submit a draft question for administrator review")
    @PostMapping("/{id}/submit")
    public QuestionResponse submit(
            @AuthenticationPrincipal AppUserPrincipal principal, @PathVariable UUID id) {
        return questionService.submitForReview(principal, id);
    }

    @Operation(
            summary = "Read a question in full",
            description = "Includes the answer key, so it is restricted to the author and administrators.")
    @GetMapping("/{id}")
    public QuestionResponse get(
            @AuthenticationPrincipal AppUserPrincipal principal, @PathVariable UUID id) {
        return questionService.getForAuthor(principal, id);
    }

    @Operation(
            summary = "Read a question as a candidate would see it",
            description = "Never contains the expected answer, the rubric, or which option is correct.")
    @GetMapping("/{id}/candidate-view")
    public CandidateQuestionView candidateView(@PathVariable UUID id) {
        return questionService.getForCandidate(id);
    }

    @Operation(summary = "A question's approval history")
    @GetMapping("/{id}/history")
    public List<ReviewRecordResponse> history(
            @AuthenticationPrincipal AppUserPrincipal principal, @PathVariable UUID id) {
        return questionService.reviewHistory(principal, id);
    }

    @Operation(
            summary = "List my questions",
            description = "Scoped to the caller's own authored questions.")
    @GetMapping("/mine")
    public PageResponse<QuestionResponse> mine(
            @AuthenticationPrincipal AppUserPrincipal principal,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) UUID skillId,
            @RequestParam(required = false) Difficulty difficulty,
            @RequestParam(required = false) ReviewStatus reviewStatus,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size,
            @RequestParam(required = false) String[] sort) {
        return PageResponse.from(
                questionService.search(
                        search,
                        skillId,
                        null,
                        difficulty,
                        reviewStatus,
                        principal.id(),
                        false,
                        PageableFactory.of(
                                page, size, sort, SORTABLE, Sort.by(Sort.Direction.DESC, "createdAt"))));
    }
}
