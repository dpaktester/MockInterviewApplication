package com.nextroundprep.coding;

import static org.assertj.core.api.Assertions.assertThat;

import com.nextroundprep.coding.entity.ComparisonMode;
import com.nextroundprep.coding.service.OutputComparator;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * The comparator decides pass/fail for every provider, so each mode is
 * pinned here rather than exercised indirectly through the flow tests.
 */
class OutputComparatorTest {

    private final OutputComparator comparator = new OutputComparator();

    @Test
    @DisplayName("EXACT requires a byte-for-byte match after line-ending normalisation")
    void exactIsStrict() {
        assertThat(comparator.matches("42\n", "42\n", ComparisonMode.EXACT)).isTrue();
        assertThat(comparator.matches("42\n", "42\r\n", ComparisonMode.EXACT)).isTrue();
        assertThat(comparator.matches("42\n", "42", ComparisonMode.EXACT)).isFalse();
        assertThat(comparator.matches("42", " 42", ComparisonMode.EXACT)).isFalse();
    }

    @Test
    @DisplayName("TRIMMED_EXACT forgives trailing whitespace and a missing final newline")
    void trimmedForgivesTrailingWhitespace() {
        assertThat(comparator.matches("42\n", "42", ComparisonMode.TRIMMED_EXACT)).isTrue();
        assertThat(comparator.matches("42", "42   \n\n", ComparisonMode.TRIMMED_EXACT)).isTrue();
        assertThat(comparator.matches("a\nb\n", "a   \nb", ComparisonMode.TRIMMED_EXACT)).isTrue();
    }

    @Test
    @DisplayName("TRIMMED_EXACT still fails on a different value")
    void trimmedDoesNotForgiveContent() {
        assertThat(comparator.matches("42", "43", ComparisonMode.TRIMMED_EXACT)).isFalse();
        assertThat(comparator.matches("a\nb", "b\na", ComparisonMode.TRIMMED_EXACT)).isFalse();
    }

    @Test
    @DisplayName("IGNORE_WHITESPACE collapses all whitespace runs")
    void ignoreWhitespaceCollapses() {
        assertThat(comparator.matches("1 2 3", "1\n2\t3", ComparisonMode.IGNORE_WHITESPACE))
                .isTrue();
        assertThat(comparator.matches("1 2 3", "123", ComparisonMode.IGNORE_WHITESPACE)).isFalse();
    }

    @Test
    @DisplayName("IGNORE_CASE compares case-insensitively")
    void ignoreCase() {
        assertThat(comparator.matches("True", "true", ComparisonMode.IGNORE_CASE)).isTrue();
        assertThat(comparator.matches("True", "false", ComparisonMode.IGNORE_CASE)).isFalse();
    }

    @Test
    @DisplayName("NUMERIC_TOLERANCE accepts tiny floating point drift")
    void numericTolerance() {
        assertThat(comparator.matches("3.14159265", "3.141592651", ComparisonMode.NUMERIC_TOLERANCE))
                .isTrue();
        assertThat(comparator.matches("3.14", "3.15", ComparisonMode.NUMERIC_TOLERANCE)).isFalse();
    }

    @Test
    @DisplayName("NUMERIC_TOLERANCE still compares non-numeric tokens exactly")
    void numericToleranceChecksLabels() {
        assertThat(comparator.matches("sum 10", "sum 10.0000001", ComparisonMode.NUMERIC_TOLERANCE))
                .isTrue();
        assertThat(comparator.matches("sum 10", "total 10", ComparisonMode.NUMERIC_TOLERANCE))
                .isFalse();
        assertThat(comparator.matches("1 2", "1 2 3", ComparisonMode.NUMERIC_TOLERANCE)).isFalse();
    }

    @Test
    @DisplayName("UNORDERED_LINES treats the output as a set of lines")
    void unorderedLines() {
        assertThat(comparator.matches("a\nb\nc", "c\nb\na", ComparisonMode.UNORDERED_LINES))
                .isTrue();
        assertThat(comparator.matches("a\nb", "a\nb\nc", ComparisonMode.UNORDERED_LINES)).isFalse();
    }

    @Test
    @DisplayName("A null program output never passes a non-empty expectation")
    void nullOutputFails() {
        assertThat(comparator.matches("42", null, ComparisonMode.TRIMMED_EXACT)).isFalse();
        assertThat(comparator.matches("", null, ComparisonMode.TRIMMED_EXACT)).isTrue();
    }
}
