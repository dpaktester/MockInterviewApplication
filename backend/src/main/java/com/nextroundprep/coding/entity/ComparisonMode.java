package com.nextroundprep.coding.entity;

/** How actual program output is compared with the expected output. */
public enum ComparisonMode {
    /** Byte-for-byte. */
    EXACT,
    /** Trailing/leading whitespace of the whole output removed on both sides. */
    TRIMMED_EXACT,
    /** All whitespace runs collapsed, then compared. */
    IGNORE_WHITESPACE,
    /** Trimmed, then case-insensitive. */
    IGNORE_CASE,
    /** Token-wise numeric comparison with a small absolute tolerance. */
    NUMERIC_TOLERANCE,
    /** Lines compared as a multiset, so ordering does not matter. */
    UNORDERED_LINES
}
