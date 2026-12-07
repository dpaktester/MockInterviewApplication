package com.nextroundprep.results.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** One point on the candidate's progress timeline. */
public record ProgressPointResponse(
        UUID sessionId,
        String title,
        Instant completedAt,
        BigDecimal overallPercentage,
        BigDecimal objectivePercentage,
        BigDecimal codingPercentage,
        BigDecimal behavioralPercentage,
        String readinessLevel) {}
