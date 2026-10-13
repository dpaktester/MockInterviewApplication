package com.nextroundprep.results.dto;

import java.math.BigDecimal;
import java.util.UUID;

/** A rubric as offered to a reviewer marking a behavioral answer. */
public record RubricResponse(
        UUID id,
        String code,
        String competency,
        String name,
        String description,
        BigDecimal maxScore,
        String criteriaJson,
        boolean active) {}
