package com.nextroundprep.assessment.entity;

/** The candidate's progress on one served question. */
public enum AssessmentQuestionStatus {
    PENDING,
    ANSWERED,
    SKIPPED,
    /** Marked by the candidate to revisit before submitting. */
    FLAGGED
}
