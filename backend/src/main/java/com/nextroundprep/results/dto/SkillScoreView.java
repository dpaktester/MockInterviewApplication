package com.nextroundprep.results.dto;

import java.math.BigDecimal;
import java.util.UUID;

/** Per-skill row of the results dashboard. */
public record SkillScoreView(
        UUID skillId,
        String skillName,
        BigDecimal score,
        BigDecimal maxScore,
        BigDecimal percentage,
        int questionsAttempted,
        int questionsCorrect) {}
