package com.nextroundprep.question.entity;

/**
 * Question difficulty.
 *
 * <p>Ordinal order is meaningful: the adaptive engine steps up and down this
 * ladder, so values must stay in ascending order of difficulty.
 */
public enum Difficulty {
    EASY,
    MEDIUM,
    HARD,
    EXPERT;

    /** The next harder level, or this one when already at the top. */
    public Difficulty harder() {
        return this == EXPERT ? this : values()[ordinal() + 1];
    }

    /** The next easier level, or this one when already at the bottom. */
    public Difficulty easier() {
        return this == EASY ? this : values()[ordinal() - 1];
    }
}
