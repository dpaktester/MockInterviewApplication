package com.nextroundprep.catalog.entity;

/** How central a skill is to a job role. Drives question-mix weighting. */
public enum SkillImportance {
    /** Must be assessed. A config that drops a core skill is incomplete. */
    CORE,
    /** Assessed when there is room in the question budget. */
    SECONDARY,
    /** Only assessed if the candidate claims it. */
    NICE_TO_HAVE
}
