package com.nextroundprep.results.controller;

import com.nextroundprep.results.dto.ProgressPointResponse;
import com.nextroundprep.results.dto.ResultResponse;
import com.nextroundprep.results.dto.RubricResponse;
import com.nextroundprep.results.dto.RubricScoreRequest;
import com.nextroundprep.results.dto.RubricScoreResponse;
import com.nextroundprep.results.service.BehavioralScoringService;
import com.nextroundprep.results.service.ReportExportService;
import com.nextroundprep.results.service.ResultService;
import com.nextroundprep.security.AppUserPrincipal;
import com.nextroundprep.user.entity.User;
import com.nextroundprep.user.repository.UserRepository;
import jakarta.validation.Valid;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Results, reports and behavioral marking.
 *
 * <p>Read access is enforced in {@link ResultService} so every entry point —
 * JSON, PDF and CSV — goes through the same check and a new export format
 * cannot accidentally skip it.
 */
@RestController
@RequestMapping("/api/v1")
public class ResultController {

    private final ResultService results;
    private final ReportExportService exporter;
    private final BehavioralScoringService behavioral;
    private final UserRepository users;

    public ResultController(
            ResultService results,
            ReportExportService exporter,
            BehavioralScoringService behavioral,
            UserRepository users) {
        this.results = results;
        this.exporter = exporter;
        this.behavioral = behavioral;
        this.users = users;
    }

    /** The results dashboard for one interview. */
    @GetMapping("/sessions/{sessionId}/result")
    public ResultResponse result(
            @AuthenticationPrincipal AppUserPrincipal principal, @PathVariable UUID sessionId) {
        return results.forSession(sessionId, principal);
    }

    /** Recomputes after a reviewer has marked behavioral answers. */
    @PostMapping("/sessions/{sessionId}/result/recompute")
    @PreAuthorize("hasAnyRole('ADMIN', 'RECRUITER')")
    public ResultResponse recompute(
            @AuthenticationPrincipal AppUserPrincipal principal, @PathVariable UUID sessionId) {
        return results.recompute(sessionId, principal);
    }

    @GetMapping("/sessions/{sessionId}/result/export.csv")
    public ResponseEntity<byte[]> exportCsv(
            @AuthenticationPrincipal AppUserPrincipal principal, @PathVariable UUID sessionId) {

        String csv = exporter.toCsv(results.forSession(sessionId, principal));
        return ResponseEntity.ok()
                .contentType(MediaType.TEXT_PLAIN)
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"next-round-prep-result-" + sessionId + ".csv\"")
                .body(csv.getBytes(StandardCharsets.UTF_8));
    }

    @GetMapping("/sessions/{sessionId}/result/export.pdf")
    public ResponseEntity<byte[]> exportPdf(
            @AuthenticationPrincipal AppUserPrincipal principal, @PathVariable UUID sessionId) {

        byte[] pdf = exporter.toPdf(results.forSession(sessionId, principal));
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"next-round-prep-result-" + sessionId + ".pdf\"")
                .body(pdf);
    }

    /** Historical progress for one candidate. */
    @GetMapping("/candidates/{candidateId}/progress-history")
    public List<ProgressPointResponse> progress(
            @AuthenticationPrincipal AppUserPrincipal principal, @PathVariable UUID candidateId) {
        return results.progress(candidateId, principal);
    }

    // -----------------------------------------------------------------------
    // Behavioral rubrics
    // -----------------------------------------------------------------------

    @GetMapping("/rubrics")
    @PreAuthorize("hasAnyRole('ADMIN', 'RECRUITER')")
    public List<RubricResponse> rubrics() {
        return behavioral.activeRubrics();
    }

    @GetMapping("/answers/{answerId}/rubric-scores")
    @PreAuthorize("hasAnyRole('ADMIN', 'RECRUITER')")
    public List<RubricScoreResponse> rubricScores(
            @AuthenticationPrincipal AppUserPrincipal principal, @PathVariable UUID answerId) {
        return behavioral.scoresFor(answerId, principal);
    }

    /**
     * Records a reviewer's mark.
     *
     * <p>Restricted to reviewers: a candidate marking their own behavioral
     * answer would make the score meaningless.
     */
    @PutMapping("/answers/{answerId}/rubric-scores")
    @PreAuthorize("hasAnyRole('ADMIN', 'RECRUITER')")
    public RubricScoreResponse scoreRubric(
            @AuthenticationPrincipal AppUserPrincipal principal,
            @PathVariable UUID answerId,
            @Valid @RequestBody RubricScoreRequest request) {

        User reviewer = users.getReferenceById(principal.id());
        return behavioral.score(answerId, request, reviewer, principal);
    }
}
