package com.nextroundprep.assessment.service;

import com.nextroundprep.assessment.entity.SectionType;
import com.nextroundprep.common.error.ErrorCode;
import com.nextroundprep.common.exception.ApiException;

/**
 * Raised when no question at all matches a requested section.
 *
 * <p>Deliberately a 409 rather than a 500: the server is healthy, the
 * question bank simply cannot answer the request, and the fix is to widen the
 * configuration or add questions.
 */
public class NoQuestionsAvailableException extends ApiException {

    public NoQuestionsAvailableException(SectionType sectionType, int experienceMonths) {
        super(
                ErrorCode.NO_QUESTIONS_AVAILABLE,
                "No approved questions match the "
                        + sectionType
                        + " section for a candidate with "
                        + experienceMonths
                        + " month(s) of experience. Widen the selected skills or add questions to"
                        + " the bank.");
    }

    public NoQuestionsAvailableException(String message) {
        super(ErrorCode.NO_QUESTIONS_AVAILABLE, message);
    }
}
