package com.nextroundprep.results.dto;

/**
 * One line of the "how was this calculated" explanation (spec 11).
 *
 * <p>{@code formula} is the arithmetic with the real numbers substituted in,
 * not a template, so a reader can check the result by hand.
 */
public record CalculationStepView(String label, String formula, String result, String note) {

    public static CalculationStepView of(String label, String formula, String result) {
        return new CalculationStepView(label, formula, result, null);
    }
}
