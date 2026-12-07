package com.nextroundprep.common.exception;

import com.nextroundprep.common.error.ErrorCode;
import com.nextroundprep.common.error.FieldErrorItem;
import java.util.List;

/**
 * Base class for every failure the application raises deliberately.
 *
 * <p>Carrying the {@link ErrorCode} on the exception keeps the HTTP mapping in
 * one place: {@code GlobalExceptionHandler} never has to guess a status from
 * the exception type, and a service can change the code it raises without the
 * web layer being edited in step.
 *
 * <p>Stack traces are suppressed. These exceptions describe expected,
 * handled outcomes (a missing row, a duplicate, a forbidden action) that occur
 * at ordinary request rates, and filling in a trace for each one is pure
 * overhead — the handler logs the request path and trace id instead.
 */
public abstract class ApiException extends RuntimeException {

    private final transient ErrorCode errorCode;
    private final transient List<FieldErrorItem> fieldErrors;

    protected ApiException(ErrorCode errorCode, String message) {
        this(errorCode, message, List.of());
    }

    protected ApiException(ErrorCode errorCode, String message, List<FieldErrorItem> fieldErrors) {
        super(message, null, false, false);
        this.errorCode = errorCode;
        this.fieldErrors = fieldErrors == null ? List.of() : List.copyOf(fieldErrors);
    }

    public ErrorCode getErrorCode() {
        return errorCode;
    }

    public List<FieldErrorItem> getFieldErrors() {
        return fieldErrors;
    }
}
