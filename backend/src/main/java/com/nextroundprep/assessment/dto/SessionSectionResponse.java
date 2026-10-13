package com.nextroundprep.assessment.dto;

import com.nextroundprep.assessment.entity.AssessmentSessionSection;
import com.nextroundprep.assessment.entity.SectionStatus;
import com.nextroundprep.assessment.entity.SectionType;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record SessionSectionResponse(
        UUID id,
        SectionType sectionType,
        String title,
        int displayOrder,
        int durationMinutes,
        BigDecimal weight,
        SectionStatus status,
        int questionCount,
        Instant startedAt,
        Instant completedAt) {

    public static SessionSectionResponse from(AssessmentSessionSection section, int questionCount) {
        return new SessionSectionResponse(
                section.getId(),
                section.getSectionType(),
                section.getTitle(),
                section.getDisplayOrder(),
                section.getDurationMinutes(),
                section.getWeight(),
                section.getStatus(),
                questionCount,
                section.getStartedAt(),
                section.getCompletedAt());
    }
}
