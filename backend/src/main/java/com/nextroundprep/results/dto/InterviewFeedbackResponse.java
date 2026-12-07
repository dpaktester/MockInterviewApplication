package com.nextroundprep.results.dto;

import com.nextroundprep.results.entity.InterviewFeedback;
import com.nextroundprep.results.entity.Recommendation;
import java.time.Instant;
import java.util.UUID;

public record InterviewFeedbackResponse(
        UUID id,
        UUID sessionId,
        UUID recruiterId,
        String recruiterName,
        Recommendation overallRecommendation,
        String strengths,
        String concerns,
        String notes,
        String competencyRatingsJson,
        Instant createdAt,
        Instant updatedAt) {

    public static InterviewFeedbackResponse from(InterviewFeedback feedback) {
        return new InterviewFeedbackResponse(
                feedback.getId(),
                feedback.getSession().getId(),
                feedback.getRecruiter().getId(),
                feedback.getRecruiter().getFullName(),
                feedback.getOverallRecommendation(),
                feedback.getStrengths(),
                feedback.getConcerns(),
                feedback.getNotes(),
                feedback.getCompetencyRatingsJson(),
                feedback.getCreatedAt(),
                feedback.getUpdatedAt());
    }
}
