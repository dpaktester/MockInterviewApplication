package com.nextroundprep.common.exception;

import com.nextroundprep.common.error.ErrorCode;
import com.nextroundprep.common.error.FieldErrorItem;
import java.util.List;

/**
 * Request content failed a rule that bean validation cannot express — for
 * example "a MULTI_SELECT question needs at least two correct options".
 */
public class ValidationException extends ApiException {

    public ValidationException(String message) {
        super(ErrorCode.VALIDATION_FAILED, message);
    }

    public ValidationException(String message, List<FieldErrorItem> fieldErrors) {
        super(ErrorCode.VALIDATION_FAILED, message, fieldErrors);
    }

    public static ValidationException field(String field, String message) {
        return new ValidationException(
                "Request validation failed", List.of(new FieldErrorItem(field, message)));
    }
}
