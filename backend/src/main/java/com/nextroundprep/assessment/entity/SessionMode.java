package com.nextroundprep.assessment.entity;

/** Why the session was created, which changes how strictly it is timed. */
public enum SessionMode {
    /** A full mock interview across the configured sections. */
    FULL_INTERVIEW,

    /** Untimed practice; results are not reported to recruiters. */
    PRACTICE,

    /** A single section, used for focused drilling. */
    SINGLE_SECTION
}
