package com.nextroundprep.assessment.dto;

import com.nextroundprep.assessment.entity.AssessmentSession;
import com.nextroundprep.assessment.entity.DifficultyPreference;
import com.nextroundprep.assessment.entity.SessionMode;
import com.nextroundprep.assessment.entity.SessionStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** A session as the candidate sees it, with no answer keys anywhere. */
public record SessionResponse(
        UUID id,
        String title,
        SessionStatus status,
        SessionMode mode,
        boolean adaptive,
        DifficultyPreference difficultyPreference,
        int requestedDurationMinutes,
        int experienceMonthsSnapshot,
        BigDecimal objectiveWeight,
        BigDecimal codingWeight,
        BigDecimal behavioralWeight,
        UUID jobRoleId,
        String jobRoleTitle,
        int totalQuestions,
        Instant startedAt,
        Instant expiresAt,
        Instant submittedAt,
        Long secondsRemaining,
        List<SessionSectionResponse> sections,
        List<String> warnings,
        Instant createdAt) {

    public static SessionResponse from(
            AssessmentSession session,
            List<SessionSectionResponse> sections,
            List<String> warnings,
            Instant now) {
        return new SessionResponse(
                session.getId(),
                session.getTitle(),
                session.getStatus(),
                session.getMode(),
                session.isAdaptive(),
                session.getDifficultyPreference(),
                session.getRequestedDurationMinutes(),
                session.getExperienceMonthsSnapshot(),
                session.getObjectiveWeight(),
                session.getCodingWeight(),
                session.getBehavioralWeight(),
                session.getJobRole() == null ? null : session.getJobRole().getId(),
                session.getJobRole() == null ? null : session.getJobRole().getTitle(),
                session.getQuestions().size(),
                session.getStartedAt(),
                session.getExpiresAt(),
                session.getSubmittedAt(),
                session.getStartedAt() == null ? null : session.secondsRemaining(now),
                sections,
                warnings == null ? List.of() : warnings,
                session.getCreatedAt());
    }
}
