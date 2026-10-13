package com.nextroundprep.results.dto;

import com.nextroundprep.results.entity.CandidateFeedback;
import java.time.Instant;
import java.util.UUID;

public record CandidateFeedbackResponse(
        UUID id,
        UUID sessionId,
        UUID authorId,
        String authorName,
        String content,
        Integer rating,
        Instant createdAt) {

    public static CandidateFeedbackResponse from(CandidateFeedback feedback) {
        return new CandidateFeedbackResponse(
                feedback.getId(),
                feedback.getSession().getId(),
                feedback.getAuthor().getId(),
                feedback.getAuthor().getFullName(),
                feedback.getContent(),
                feedback.getRating(),
                feedback.getCreatedAt());
    }
}
