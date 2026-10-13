package com.nextroundprep.results.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** One stored rubric mark, with the evidence that justified it. */
public record RubricScoreResponse(
        UUID id,
        UUID rubricId,
        String rubricCode,
        String competency,
        String rubricName,
        BigDecimal score,
        BigDecimal maxScore,
        String evidence,
        String rationale,
        boolean aiAssisted,
        boolean reviewed,
        Instant reviewedAt) {}
