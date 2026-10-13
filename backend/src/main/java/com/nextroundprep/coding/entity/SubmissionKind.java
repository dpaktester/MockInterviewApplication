package com.nextroundprep.coding.entity;

/**
 * Why the code was executed.
 *
 * <p>{@link #RUN} executes PUBLIC test cases only and never scores.
 * {@link #SUBMIT} executes PUBLIC and HIDDEN cases and produces the score.
 */
public enum SubmissionKind {
    RUN,
    SUBMIT;

    public boolean includesHiddenTests() {
        return this == SUBMIT;
    }
}
