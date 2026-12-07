package com.nextroundprep.assessment.controller;

import com.nextroundprep.assessment.dto.AnswerStateResponse;
import com.nextroundprep.assessment.dto.InterviewConfigRequest;
import com.nextroundprep.assessment.dto.SaveAnswerRequest;
import com.nextroundprep.assessment.dto.ServedQuestionResponse;
import com.nextroundprep.assessment.dto.SessionResponse;
import com.nextroundprep.assessment.service.AssessmentService;
import com.nextroundprep.common.dto.PageResponse;
import com.nextroundprep.common.dto.PageableFactory;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import com.nextroundprep.security.AppUserPrincipal;

/**
 * The candidate's interview endpoints.
 *
 * <p>Ownership is checked in the service for every operation, so there is no
 * route here that another candidate could reach with a guessed id.
 */
@RestController
@RequestMapping("/api/v1/assessments")
public class AssessmentController {

    private static final java.util.Set<String> SORTS =
            java.util.Set.of("createdAt", "title", "status");

    private final AssessmentService service;

    public AssessmentController(AssessmentService service) {
        this.service = service;
    }

    /** Runs the setup wizard and generates the interview. */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public SessionResponse create(
            @AuthenticationPrincipal AppUserPrincipal principal,
            @Valid @RequestBody InterviewConfigRequest request) {
        return service.create(principal, request);
    }

    @GetMapping
    public PageResponse<SessionResponse> list(
            @AuthenticationPrincipal AppUserPrincipal principal,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String[] sort) {
        Pageable pageable =
                PageableFactory.of(
                        page,
                        size,
                        sort,
                        SORTS,
                        org.springframework.data.domain.Sort.by(
                                org.springframework.data.domain.Sort.Direction.DESC, "createdAt"));
        return service.listMine(principal, pageable);
    }

    @GetMapping("/{id}")
    public SessionResponse get(
            @AuthenticationPrincipal AppUserPrincipal principal, @PathVariable UUID id) {
        return service.get(principal, id);
    }

    @PostMapping("/{id}/start")
    public SessionResponse start(
            @AuthenticationPrincipal AppUserPrincipal principal, @PathVariable UUID id) {
        return service.start(principal, id);
    }

    @GetMapping("/{id}/questions")
    public List<ServedQuestionResponse> questions(
            @AuthenticationPrincipal AppUserPrincipal principal, @PathVariable UUID id) {
        return service.questions(principal, id);
    }

    /** The next unanswered question; 204 when there is none left. */
    @GetMapping("/{id}/questions/next")
    public ResponseEntity<ServedQuestionResponse> next(
            @AuthenticationPrincipal AppUserPrincipal principal, @PathVariable UUID id) {
        return service.next(principal, id)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.noContent().build());
    }

    @GetMapping("/{id}/questions/{questionId}")
    public ServedQuestionResponse question(
            @AuthenticationPrincipal AppUserPrincipal principal,
            @PathVariable UUID id,
            @PathVariable UUID questionId) {
        return service.question(principal, id, questionId);
    }

    /** Autosave. Idempotent, so the client may call it on every keystroke pause. */
    @PutMapping("/{id}/questions/{questionId}/answer")
    public ServedQuestionResponse saveAnswer(
            @AuthenticationPrincipal AppUserPrincipal principal,
            @PathVariable UUID id,
            @PathVariable UUID questionId,
            @Valid @RequestBody SaveAnswerRequest request) {
        return service.saveAnswer(principal, id, questionId, request);
    }

    @PostMapping("/{id}/questions/{questionId}/skip")
    public ServedQuestionResponse skip(
            @AuthenticationPrincipal AppUserPrincipal principal,
            @PathVariable UUID id,
            @PathVariable UUID questionId) {
        return service.skip(principal, id, questionId);
    }

    @GetMapping("/{id}/review")
    public List<AnswerStateResponse> review(
            @AuthenticationPrincipal AppUserPrincipal principal, @PathVariable UUID id) {
        return service.review(principal, id);
    }

    @PostMapping("/{id}/submit")
    public SessionResponse submit(
            @AuthenticationPrincipal AppUserPrincipal principal, @PathVariable UUID id) {
        return service.submit(principal, id);
    }

    @PostMapping("/{id}/abandon")
    public SessionResponse abandon(
            @AuthenticationPrincipal AppUserPrincipal principal, @PathVariable UUID id) {
        return service.abandon(principal, id);
    }
}
