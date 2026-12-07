package com.nextroundprep.results.dto;

import java.math.BigDecimal;

/** Per-topic or per-difficulty row of the results dashboard. */
public record BucketScoreView(
        String label,
        BigDecimal score,
        BigDecimal maxScore,
        BigDecimal percentage,
        int questionsAttempted,
        int questionsCorrect) {}
