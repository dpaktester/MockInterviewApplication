package com.nextroundprep.document.service;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

/**
 * Guesses total experience from a phrase like "6+ years of experience".
 *
 * <p>A convenience that pre-fills one wizard field, nothing more. The
 * candidate always sees and can correct the number, so the detector is tuned
 * to stay silent rather than guess: it only fires on an explicit self-stated
 * duration near the word "experience", and it ignores date ranges, which
 * would need real résumé structure to add up correctly and would quietly
 * double-count overlapping roles if attempted naively.
 */
@Component
public class ExperienceDetector {

    /** Beyond this the match is almost certainly not a career length. */
    private static final int MAX_PLAUSIBLE_MONTHS = 60 * 12;

    private static final Pattern YEARS =
            Pattern.compile(
                    "(\\d{1,2})(?:\\s*\\+)?(?:\\.(\\d))?\\s*(?:\\+\\s*)?year?s?"
                            + "(?:[^.\\n]{0,40}?experience)",
                    Pattern.CASE_INSENSITIVE);

    private static final Pattern EXPERIENCE_THEN_YEARS =
            Pattern.compile(
                    "experience[^.\\n]{0,20}?(\\d{1,2})(?:\\s*\\+)?\\s*year?s?",
                    Pattern.CASE_INSENSITIVE);

    private static final Pattern MONTHS =
            Pattern.compile(
                    "(\\d{1,3})\\s*months?(?:[^.\\n]{0,40}?experience)", Pattern.CASE_INSENSITIVE);

    /** Total months, or null when nothing was stated clearly enough to use. */
    public Integer detect(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        String haystack = text.toLowerCase(Locale.ROOT);

        Matcher years = YEARS.matcher(haystack);
        if (years.find()) {
            int months = Integer.parseInt(years.group(1)) * 12;
            if (years.group(2) != null) {
                months += (int) Math.round(Integer.parseInt(years.group(2)) / 10.0 * 12);
            }
            return plausible(months);
        }

        Matcher reversed = EXPERIENCE_THEN_YEARS.matcher(haystack);
        if (reversed.find()) {
            return plausible(Integer.parseInt(reversed.group(1)) * 12);
        }

        Matcher months = MONTHS.matcher(haystack);
        if (months.find()) {
            return plausible(Integer.parseInt(months.group(1)));
        }
        return null;
    }

    private Integer plausible(int months) {
        return months <= 0 || months > MAX_PLAUSIBLE_MONTHS ? null : months;
    }
}
