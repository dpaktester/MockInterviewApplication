package com.nextroundprep.results.entity;

/**
 * How ready the candidate looks for a real interview at this level.
 *
 * <p>This is an indicator derived from practice performance, not a prediction
 * of employment. {@link #label()} and {@link #guidance()} exist so the UI
 * cannot invent its own wording and accidentally overclaim.
 */
public enum ReadinessLevel {
    NOT_READY,
    DEVELOPING,
    APPROACHING,
    READY,
    STRONG;

    /**
     * Banding by overall percentage.
     *
     * <p>The bands are intentionally conservative: the top band needs 85%, not
     * a bare pass, because telling someone they are "strong" on the strength of
     * a 70% practice run is not useful feedback.
     */
    public static ReadinessLevel forPercentage(double percentage) {
        if (percentage >= 85) {
            return STRONG;
        }
        if (percentage >= 70) {
            return READY;
        }
        if (percentage >= 55) {
            return APPROACHING;
        }
        if (percentage >= 35) {
            return DEVELOPING;
        }
        return NOT_READY;
    }

    public String label() {
        return switch (this) {
            case NOT_READY -> "Not yet ready";
            case DEVELOPING -> "Developing";
            case APPROACHING -> "Approaching ready";
            case READY -> "Interview ready";
            case STRONG -> "Strong";
        };
    }

    /** Deliberately phrased as practice guidance, never as a hiring verdict. */
    public String guidance() {
        return switch (this) {
            case NOT_READY ->
                    "Focus on fundamentals before attempting a timed interview at this level.";
            case DEVELOPING -> "Core knowledge is forming. Keep practising the weaker skills below.";
            case APPROACHING ->
                    "Close to the target. Tighten the specific gaps listed before interviewing.";
            case READY -> "Performance at this level is consistent with the role's expectations.";
            case STRONG ->
                    "Consistently strong across the assessed areas. Practise at a harder level.";
        };
    }
}
