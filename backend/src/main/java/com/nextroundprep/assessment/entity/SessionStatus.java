package com.nextroundprep.assessment.entity;

/**
 * The lifecycle of one mock interview.
 *
 * <pre>
 * CREATED -> IN_PROGRESS -> SUBMITTED -> EVALUATING -> COMPLETED
 *                      \-> EXPIRED
 *                      \-> ABANDONED
 * </pre>
 */
public enum SessionStatus {
    CREATED,
    IN_PROGRESS,
    SUBMITTED,
    EVALUATING,
    COMPLETED,
    EXPIRED,
    ABANDONED;

    /** Whether the candidate may still change answers. */
    public boolean isOpenForAnswers() {
        return this == CREATED || this == IN_PROGRESS;
    }

    /** Whether the run is over, whatever the reason. */
    public boolean isTerminal() {
        return this == COMPLETED || this == EXPIRED || this == ABANDONED;
    }
}
