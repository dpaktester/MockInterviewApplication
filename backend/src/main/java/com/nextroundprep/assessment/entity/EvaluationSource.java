package com.nextroundprep.assessment.entity;

/**
 * What produced a score.
 *
 * <p>Recorded per answer so a report can state honestly which parts of a
 * result were machine-graded and which still need a human.
 */
public enum EvaluationSource {
    NONE,
    /** Compared against the stored answer key. */
    AUTO_OBJECTIVE,
    /** Derived from hidden test-case results in the sandbox. */
    AUTO_TESTS,
    /** Keyword and structure heuristics against a rubric. */
    RUBRIC_HEURISTIC,
    /** A model's suggestion, always marked for human confirmation. */
    AI_ASSISTED,
    /** A reviewer's own score, which overrides everything else. */
    HUMAN
}
