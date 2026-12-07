package com.nextroundprep.coding.entity;

/**
 * Whether a test case may be shown to the candidate.
 *
 * <p>{@link #HIDDEN} rows are answer-key material: their stdin, expected
 * output and the candidate program's stdout for that case are never returned
 * to a candidate. Candidate-facing queries filter on {@link #PUBLIC} in SQL.
 */
public enum TestCaseVisibility {
    PUBLIC,
    HIDDEN
}
