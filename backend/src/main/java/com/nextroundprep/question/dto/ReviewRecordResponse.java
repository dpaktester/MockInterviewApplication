package com.nextroundprep.question.dto;

import com.nextroundprep.question.entity.QuestionReviewRecord;
import com.nextroundprep.question.entity.ReviewAction;
import com.nextroundprep.question.entity.ReviewStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.UUID;

@Schema(description = "One entry in a question's approval history")
public record ReviewRecordResponse(
        UUID id,
        ReviewAction action,
        ReviewStatus previousStatus,
        ReviewStatus newStatus,
        UUID reviewerUserId,
        String reviewerName,
        String comments,
        Instant createdAt) {

    public static ReviewRecordResponse from(QuestionReviewRecord entity) {
        return new ReviewRecordResponse(
                entity.getId(),
                entity.getAction(),
                entity.getPreviousStatus(),
                entity.getNewStatus(),
                entity.getReviewer() == null ? null : entity.getReviewer().getId(),
                entity.getReviewer() == null ? null : entity.getReviewer().getFullName(),
                entity.getComments(),
                entity.getCreatedAt());
    }
}
