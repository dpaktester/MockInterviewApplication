package com.nextroundprep.question.entity;

/**
 * Every question form the platform supports (spec section 8).
 *
 * <p>Mirrors {@code ck_questions_type} in {@code V4__question_bank.sql}; the
 * two must be changed together or inserts will fail at the database.
 */
public enum QuestionType {
    MCQ_SINGLE,
    MCQ_MULTI,
    TRUE_FALSE,
    SHORT_ANSWER,
    LONG_FORM,
    CODE_OUTPUT_PREDICTION,
    SQL_OUTPUT_PREDICTION,
    CODING_CHALLENGE,
    DEBUGGING,
    CODE_REVIEW,
    TEST_CASE_DESIGN,
    SQL_QUERY,
    API_DESIGN,
    SYSTEM_DESIGN,
    ARCHITECTURE_TRADEOFF,
    INCIDENT_SIMULATION,
    ROOT_CAUSE_ANALYSIS,
    RESUME_BASED,
    JD_BASED,
    BEHAVIORAL,
    SITUATIONAL,
    LEADERSHIP_SCENARIO;

    /** True when the type is answered by choosing from supplied options. */
    public boolean isChoiceBased() {
        return this == MCQ_SINGLE || this == MCQ_MULTI || this == TRUE_FALSE;
    }

    /** True when exactly one option may be correct. */
    public boolean isSingleChoice() {
        return this == MCQ_SINGLE || this == TRUE_FALSE;
    }

    /** True when the answer is source code executed by the runner. */
    public boolean isCoding() {
        return this == CODING_CHALLENGE || this == DEBUGGING || this == SQL_QUERY;
    }

    /**
     * True when the answer is free text a human or rubric must judge.
     *
     * <p>Drives whether the platform can score the question automatically.
     */
    public boolean isFreeText() {
        return !isChoiceBased() && !isCoding();
    }
}
