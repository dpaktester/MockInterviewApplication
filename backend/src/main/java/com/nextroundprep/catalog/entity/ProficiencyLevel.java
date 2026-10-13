package com.nextroundprep.catalog.entity;

/**
 * Self-assessed or required depth in a skill.
 *
 * <p>Ordinal position is meaningful — {@link #atLeast} compares levels — so
 * new values must be inserted in rank order, not appended.
 */
public enum ProficiencyLevel {
    BEGINNER,
    INTERMEDIATE,
    ADVANCED,
    EXPERT;

    /** True when this level meets or exceeds {@code required}. */
    public boolean atLeast(ProficiencyLevel required) {
        return ordinal() >= required.ordinal();
    }
}
