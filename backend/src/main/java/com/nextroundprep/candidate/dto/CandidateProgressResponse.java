package com.nextroundprep.candidate.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/**
 * The candidate's own readiness view.
 *
 * <p>Everything here is derived from what the candidate declared and from the
 * target role's configured requirements. It is a preparation aid, not an
 * assessment result — measured performance is reported separately.
 */
@Schema(description = "Profile completeness and target-role skill gap analysis")
public record CandidateProgressResponse(
        /** Percentage of the profile fields that carry a value, 0-100. */
        int profileCompletionPercent,
        boolean onboardingCompleted,
        boolean targetRoleSelected,
        int declaredSkillCount,
        int focusSkillCount,
        int requiredSkillCount,
        int requirementsMet,
        /**
         * Share of the target role's requirements the candidate's declared
         * proficiency satisfies, 0-100. Zero when no target role is set.
         */
        int readinessPercent,
        List<SkillGapResponse> gaps) {}
