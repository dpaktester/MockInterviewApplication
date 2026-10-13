package com.nextroundprep.results.dto;

import java.math.BigDecimal;

/**
 * One section's contribution to the overall score.
 *
 * <p>{@code selected} is carried explicitly so the UI can distinguish "scored
 * zero" from "was not part of this interview" — the two look identical if only
 * the number is sent.
 */
public record SectionScoreView(
        String section,
        boolean selected,
        BigDecimal score,
        BigDecimal maxScore,
        BigDecimal percentage,
        BigDecimal configuredWeight,
        BigDecimal normalizedWeight,
        BigDecimal weightedContribution) {

    public static SectionScoreView notSelected(String section, BigDecimal configuredWeight) {
        return new SectionScoreView(
                section,
                false,
                null,
                null,
                null,
                configuredWeight,
                BigDecimal.ZERO,
                BigDecimal.ZERO);
    }
}
