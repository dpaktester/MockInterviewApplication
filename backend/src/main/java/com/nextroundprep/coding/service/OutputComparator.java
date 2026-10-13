package com.nextroundprep.coding.service;

import com.nextroundprep.coding.entity.ComparisonMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.springframework.stereotype.Component;

/**
 * Decides whether a program's stdout satisfies a test case.
 *
 * <p>Kept separate from the runner adapters so correctness is judged by code
 * we control, identically for every provider. Line endings are normalised
 * first in every mode, because the sandbox and the authoring machine often
 * disagree about {@code \r\n}.
 */
@Component
public class OutputComparator {

    private static final double NUMERIC_TOLERANCE = 1e-6;

    public boolean matches(String expected, String actual, ComparisonMode mode) {
        String left = normaliseLineEndings(expected);
        String right = normaliseLineEndings(actual);
        return switch (mode) {
            case EXACT -> left.equals(right);
            case TRIMMED_EXACT -> trimTrailing(left).equals(trimTrailing(right));
            case IGNORE_CASE ->
                    trimTrailing(left)
                            .toLowerCase(Locale.ROOT)
                            .equals(trimTrailing(right).toLowerCase(Locale.ROOT));
            case IGNORE_WHITESPACE -> collapse(left).equals(collapse(right));
            case NUMERIC_TOLERANCE -> numericallyEqual(left, right);
            case UNORDERED_LINES -> sortedLines(left).equals(sortedLines(right));
        };
    }

    private String normaliseLineEndings(String value) {
        return value == null ? "" : value.replace("\r\n", "\n").replace('\r', '\n');
    }

    /** Drops trailing whitespace on every line and at the end of the output. */
    private String trimTrailing(String value) {
        List<String> lines = new ArrayList<>(List.of(value.split("\n", -1)));
        for (int i = 0; i < lines.size(); i++) {
            lines.set(i, lines.get(i).stripTrailing());
        }
        while (!lines.isEmpty() && lines.get(lines.size() - 1).isEmpty()) {
            lines.remove(lines.size() - 1);
        }
        return String.join("\n", lines).strip();
    }

    private String collapse(String value) {
        return value.replaceAll("\\s+", " ").strip();
    }

    private List<String> sortedLines(String value) {
        return trimTrailing(value).lines().filter(line -> !line.isBlank()).sorted().toList();
    }

    /**
     * Compares token by token. Tokens that both parse as numbers are compared
     * with a tolerance; everything else must match exactly, so a numeric mode
     * still catches a wrong label.
     */
    private boolean numericallyEqual(String expected, String actual) {
        String[] left = collapse(expected).split(" ");
        String[] right = collapse(actual).split(" ");
        if (left.length != right.length) {
            return false;
        }
        for (int i = 0; i < left.length; i++) {
            Double a = parseDouble(left[i]);
            Double b = parseDouble(right[i]);
            if (a != null && b != null) {
                if (Math.abs(a - b) > NUMERIC_TOLERANCE) {
                    return false;
                }
            } else if (!left[i].equals(right[i])) {
                return false;
            }
        }
        return true;
    }

    private Double parseDouble(String token) {
        try {
            return Double.valueOf(token);
        } catch (NumberFormatException ex) {
            return null;
        }
    }
}
