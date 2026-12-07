package com.nextroundprep.question.entity;

/**
 * Where a question stands in the editorial workflow.
 *
 * <p>Only {@link #APPROVED} questions are visible to the interview engine.
 * Candidate-authored questions enter at {@link #PENDING_REVIEW} and can never
 * be self-approved.
 */
public enum ReviewStatus {
    DRAFT,
    PENDING_REVIEW,
    APPROVED,
    REJECTED,
    ARCHIVED;

    /** True when the question may be served in an interview. */
    public boolean isUsable() {
        return this == APPROVED;
    }

    /** True when an author may still edit the question in place. */
    public boolean isEditableByAuthor() {
        return this == DRAFT || this == REJECTED;
    }
}
