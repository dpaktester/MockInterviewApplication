package com.nextroundprep.results.controller;

import com.nextroundprep.results.dto.CandidateFeedbackRequest;
import com.nextroundprep.results.dto.CandidateFeedbackResponse;
import com.nextroundprep.results.dto.InterviewFeedbackRequest;
import com.nextroundprep.results.dto.InterviewFeedbackResponse;
import com.nextroundprep.results.service.FeedbackService;
import com.nextroundprep.security.AppUserPrincipal;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Interviewer write-ups and candidate self-notes (spec 14). */
@RestController
@RequestMapping("/api/v1/feedback")
public class FeedbackController {

    private final FeedbackService feedback;

    public FeedbackController(FeedbackService feedback) {
        this.feedback = feedback;
    }

    @PutMapping("/sessions/{sessionId}/interview")
    public InterviewFeedbackResponse saveInterviewFeedback(
            @AuthenticationPrincipal AppUserPrincipal principal,
            @PathVariable UUID sessionId,
            @Valid @RequestBody InterviewFeedbackRequest request) {
        return feedback.saveInterviewFeedback(sessionId, request, principal);
    }

    @GetMapping("/sessions/{sessionId}/interview")
    public List<InterviewFeedbackResponse> interviewFeedback(
            @AuthenticationPrincipal AppUserPrincipal principal, @PathVariable UUID sessionId) {
        return feedback.interviewFeedback(sessionId, principal);
    }

    @PutMapping("/sessions/{sessionId}/candidate")
    public CandidateFeedbackResponse saveCandidateFeedback(
            @AuthenticationPrincipal AppUserPrincipal principal,
            @PathVariable UUID sessionId,
            @Valid @RequestBody CandidateFeedbackRequest request) {
        return feedback.saveCandidateFeedback(sessionId, request, principal);
    }

    @GetMapping("/sessions/{sessionId}/candidate")
    public List<CandidateFeedbackResponse> candidateFeedback(
            @AuthenticationPrincipal AppUserPrincipal principal, @PathVariable UUID sessionId) {
        return feedback.candidateFeedback(sessionId, principal);
    }

    @DeleteMapping("/candidate/{feedbackId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteCandidateFeedback(
            @AuthenticationPrincipal AppUserPrincipal principal, @PathVariable UUID feedbackId) {
        feedback.deleteCandidateFeedback(feedbackId, principal);
    }
}
