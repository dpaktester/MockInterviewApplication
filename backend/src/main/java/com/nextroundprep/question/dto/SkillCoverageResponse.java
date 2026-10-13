package com.nextroundprep.question.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.Map;
import java.util.UUID;

/**
 * How close one skill is to its question target.
 *
 * <p>The spec requires administrators to see which skill areas have reached
 * the 1,000-question target and which have not, so the shortfall is reported
 * explicitly rather than left as arithmetic for the caller.
 */
@Schema(description = "Approved question coverage for one skill")
public record SkillCoverageResponse(
        UUID skillId,
        String skillCode,
        String skillName,
        String categoryName,
        long approvedCount,
        int targetCount,
        long shortfall,
        int percentOfTarget,
        boolean targetMet,
        /** Approved counts keyed by difficulty, so thin areas are visible per level. */
        Map<String, Long> byDifficulty) {}
