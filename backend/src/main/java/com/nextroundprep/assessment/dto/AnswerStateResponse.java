package com.nextroundprep.assessment.dto;

import com.nextroundprep.assessment.entity.AssessmentQuestionStatus;
import java.util.UUID;

/** The lightweight per-question state behind the review grid. */
public record AnswerStateResponse(
        UUID assessmentQuestionId,
        int displayOrder,
        UUID sectionId,
        AssessmentQuestionStatus status,
        boolean attempted,
        int timeSpentSeconds) {}
