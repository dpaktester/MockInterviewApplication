package com.nextroundprep.question.entity;

/**
 * Outcome of a bulk import.
 *
 * <p>{@link #COMPLETED_WITH_ERRORS} is distinct from {@link #FAILED}: the
 * former means good rows were written and bad rows were reported, the latter
 * means nothing was written at all.
 */
public enum ImportStatus {
    PENDING,
    PROCESSING,
    COMPLETED,
    COMPLETED_WITH_ERRORS,
    FAILED
}
