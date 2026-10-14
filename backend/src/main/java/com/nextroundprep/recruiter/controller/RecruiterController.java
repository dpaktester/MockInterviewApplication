package com.nextroundprep.recruiter.controller;

import com.nextroundprep.assessment.entity.SessionStatus;
import com.nextroundprep.common.dto.PageResponse;
import com.nextroundprep.common.dto.PageableFactory;
import com.nextroundprep.recruiter.dto.RecruiterAnswerView;
import com.nextroundprep.recruiter.dto.RecruiterSessionView;
import com.nextroundprep.recruiter.service.RecruiterService;
import com.nextroundprep.security.AppUserPrincipal;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * The recruiter review surface.
 *
 * <p>Read-only by design. A recruiter reviews work and writes feedback (see
 * {@code /api/v1/feedback}); they never author or import questions, which is
 * the one role restriction the specification calls out explicitly.
 */
@RestController
@RequestMapping("/api/v1/recruiter")
@PreAuthorize("hasAnyRole('RECRUITER','ADMIN')")
public class RecruiterController {

    private static final Set<String> SORTS = Set.of("createdAt", "submittedAt", "status");

    private final RecruiterService recruiter;

    public RecruiterController(RecruiterService recruiter) {
        this.recruiter = recruiter;
    }

    @GetMapping("/sessions")
    public PageResponse<RecruiterSessionView> sessions(
            @AuthenticationPrincipal AppUserPrincipal principal,
            @RequestParam(required = false) UUID candidateId,
            @RequestParam(required = false) SessionStatus status,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size,
            @RequestParam(required = false) String[] sort) {

        Pageable pageable =
                PageableFactory.of(page, size, sort, SORTS, Sort.by("createdAt").descending());
        return PageResponse.from(recruiter.sessions(candidateId, status, principal, pageable));
    }

    /**
     * The answers for one session, so a reviewer can read them and score the
     * free-text ones. This is the only place the API hands out an answer id,
     * which {@code /api/v1/answers/{answerId}/rubric-scores} requires.
     */
    @GetMapping("/sessions/{sessionId}/answers")
    public List<RecruiterAnswerView> answers(
            @AuthenticationPrincipal AppUserPrincipal principal, @PathVariable UUID sessionId) {
        return recruiter.answers(sessionId, principal);
    }
}
