package com.nextroundprep.assessment.entity;

/** Progress through one section of a session. */
public enum SectionStatus {
    NOT_STARTED,
    IN_PROGRESS,
    COMPLETED,
    /** No questions could be found for this section; it is not presented. */
    SKIPPED
}
