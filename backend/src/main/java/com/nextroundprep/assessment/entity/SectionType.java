package com.nextroundprep.assessment.entity;

import com.nextroundprep.question.entity.QuestionType;
import java.util.List;

/**
 * The three assessment types the platform supports, independently or combined
 * in one interview.
 */
public enum SectionType {
    /** MCQs, true/false, output prediction — machine-scorable. */
    OBJECTIVE,

    /** IDE-based coding and problem solving. */
    CODING,

    /** Behavioral and company-fit, scored against a rubric. */
    BEHAVIORAL;

    /** Whether answers in this section can be graded without a human. */
    public boolean isAutoScorable() {
        return this == OBJECTIVE;
    }

    /**
     * The question forms that belong in this section.
     *
     * <p>Kept here rather than on {@link QuestionType} so the question bank
     * stays independent of the assessment module: the bank does not need to
     * know interviews exist.
     */
    public List<QuestionType> questionTypes() {
        return switch (this) {
            case OBJECTIVE ->
                    List.of(
                            QuestionType.MCQ_SINGLE,
                            QuestionType.MCQ_MULTI,
                            QuestionType.TRUE_FALSE,
                            QuestionType.SHORT_ANSWER,
                            QuestionType.CODE_OUTPUT_PREDICTION,
                            QuestionType.SQL_OUTPUT_PREDICTION);
            case CODING ->
                    List.of(
                            QuestionType.CODING_CHALLENGE,
                            QuestionType.DEBUGGING,
                            QuestionType.SQL_QUERY,
                            QuestionType.CODE_REVIEW,
                            QuestionType.TEST_CASE_DESIGN,
                            QuestionType.API_DESIGN,
                            QuestionType.SYSTEM_DESIGN,
                            QuestionType.ARCHITECTURE_TRADEOFF);
            case BEHAVIORAL ->
                    List.of(
                            QuestionType.BEHAVIORAL,
                            QuestionType.SITUATIONAL,
                            QuestionType.LEADERSHIP_SCENARIO,
                            QuestionType.INCIDENT_SIMULATION,
                            QuestionType.ROOT_CAUSE_ANALYSIS,
                            QuestionType.RESUME_BASED,
                            QuestionType.JD_BASED,
                            QuestionType.LONG_FORM);
        };
    }
}
