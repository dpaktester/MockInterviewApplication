package com.nextroundprep.assessment.entity;

import com.nextroundprep.question.entity.Difficulty;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * How hard the candidate asked the interview to be.
 *
 * <p>Each preference carries its own target mix rather than a single
 * difficulty, because an interview made entirely of one level tests nothing
 * about range. {@link #ADAPTIVE} starts from the balanced mix and then moves
 * with observed performance.
 */
public enum DifficultyPreference {
    EASY,
    BALANCED,
    HARD,
    ADAPTIVE;

    /** Whether the engine should react to the candidate's answers as it goes. */
    public boolean isAdaptive() {
        return this == ADAPTIVE;
    }

    /**
     * The intended proportion of each difficulty, as weights that sum to 100.
     *
     * @return an ordered map, easiest first
     */
    public Map<Difficulty, Integer> targetMix() {
        Map<Difficulty, Integer> mix = new LinkedHashMap<>();
        switch (this) {
            case EASY -> {
                mix.put(Difficulty.EASY, 55);
                mix.put(Difficulty.MEDIUM, 35);
                mix.put(Difficulty.HARD, 10);
                mix.put(Difficulty.EXPERT, 0);
            }
            case HARD -> {
                mix.put(Difficulty.EASY, 5);
                mix.put(Difficulty.MEDIUM, 25);
                mix.put(Difficulty.HARD, 45);
                mix.put(Difficulty.EXPERT, 25);
            }
            default -> {
                mix.put(Difficulty.EASY, 25);
                mix.put(Difficulty.MEDIUM, 40);
                mix.put(Difficulty.HARD, 25);
                mix.put(Difficulty.EXPERT, 10);
            }
        }
        return mix;
    }

    /** The level the engine opens with before it has any evidence. */
    public Difficulty startingDifficulty() {
        return switch (this) {
            case EASY -> Difficulty.EASY;
            case HARD -> Difficulty.HARD;
            default -> Difficulty.MEDIUM;
        };
    }
}
