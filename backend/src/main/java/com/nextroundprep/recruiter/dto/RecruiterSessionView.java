package com.nextroundprep.recruiter.dto;

import com.nextroundprep.assessment.entity.AssessmentSession;
import com.nextroundprep.assessment.entity.SessionStatus;
import com.nextroundprep.results.entity.AssessmentResult;
import com.nextroundprep.results.entity.ReadinessLevel;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * One row in the recruiter's review queue.
 *
 * <p>Deliberately thin: enough to decide what to open next, and nothing that
 * would turn a list endpoint into a bulk export of candidate performance.
 * Score fields stay null until the session has been scored.
 */
public record RecruiterSessionView(
        UUID sessionId,
        UUID candidateId,
        String candidateName,
        String candidateEmail,
        String title,
        String jobRoleTitle,
        SessionStatus status,
        Instant submittedAt,
        Instant createdAt,
        BigDecimal overallPercentage,
        ReadinessLevel readinessLevel,
        boolean requiresHumanReview,
        boolean scored) {

    public static RecruiterSessionView of(AssessmentSession session, AssessmentResult result) {
        return new RecruiterSessionView(
                session.getId(),
                session.getCandidate().getId(),
                session.getCandidate().getFullName(),
                session.getCandidate().getEmail(),
                session.getTitle(),
                session.getJobRole() == null ? null : session.getJobRole().getTitle(),
                session.getStatus(),
                session.getSubmittedAt(),
                session.getCreatedAt(),
                result == null ? null : result.getOverallPercentage(),
                result == null ? null : result.getReadinessLevel(),
                result != null && result.isRequiresHumanReview(),
                result != null);
    }
}
