package com.nextroundprep.coding.controller;

import com.nextroundprep.coding.dto.ChallengeResponse;
import com.nextroundprep.coding.dto.CodeRunRequest;
import com.nextroundprep.coding.dto.SubmissionResponse;
import com.nextroundprep.coding.service.CodeExecutionService;
import com.nextroundprep.common.dto.PageResponse;
import com.nextroundprep.common.dto.PageableFactory;
import com.nextroundprep.security.AppUserPrincipal;
import jakarta.validation.Valid;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * The online IDE's endpoints.
 *
 * <p>Nothing here can return answer-key material: the challenge projection
 * omits hidden test cases and the reference solution, and submission results
 * report hidden cases only as aggregate counts.
 */
@RestController
@RequestMapping("/api/v1/coding")
public class CodingController {

    private static final Set<String> SORTS = Set.of("createdAt");

    private final CodeExecutionService service;

    public CodingController(CodeExecutionService service) {
        this.service = service;
    }

    /** The problem statement, language options, starter code and samples. */
    @GetMapping("/challenges/{id}")
    public ChallengeResponse challenge(@PathVariable UUID id) {
        return service.getChallenge(id);
    }

    /** Executes against the PUBLIC test cases. Does not score. */
    @PostMapping("/challenges/{id}/run")
    public SubmissionResponse run(
            @AuthenticationPrincipal AppUserPrincipal principal,
            @PathVariable UUID id,
            @Valid @RequestBody CodeRunRequest request) {
        return service.run(principal, id, request);
    }

    /** Executes against every test case and scores the attempt. */
    @PostMapping("/challenges/{id}/submit")
    public SubmissionResponse submit(
            @AuthenticationPrincipal AppUserPrincipal principal,
            @PathVariable UUID id,
            @Valid @RequestBody CodeRunRequest request) {
        return service.submit(principal, id, request);
    }

    /** The caller's own attempts on this challenge, newest first. */
    @GetMapping("/challenges/{id}/submissions")
    public PageResponse<SubmissionResponse> history(
            @AuthenticationPrincipal AppUserPrincipal principal,
            @PathVariable UUID id,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String[] sort) {
        Pageable pageable =
                PageableFactory.of(
                        page, size, sort, SORTS, Sort.by(Sort.Direction.DESC, "createdAt"));
        return service.history(principal, id, pageable);
    }

    @GetMapping("/submissions/{submissionId}")
    public SubmissionResponse submission(
            @AuthenticationPrincipal AppUserPrincipal principal, @PathVariable UUID submissionId) {
        return service.getSubmission(principal, submissionId);
    }
}
