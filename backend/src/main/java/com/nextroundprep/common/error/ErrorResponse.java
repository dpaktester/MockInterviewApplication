package com.nextroundprep.common.error;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.Instant;
import java.util.List;

/**
 * The single error shape returned by every endpoint.
 *
 * <p>Never carries stack traces, SQL fragments or internal class names; the
 * {@code traceId} is the only handle a caller needs in order to ask an operator
 * to look up the corresponding server-side log entry.
 *
 * @param timestamp when the failure was rendered, in UTC
 * @param status the HTTP status code, duplicated in the body for clients that only log the payload
 * @param error machine-readable {@link ErrorCode} name
 * @param message human-readable summary, safe to show to an end user
 * @param path the request path that failed
 * @param traceId correlation id, also emitted on the server log line
 * @param fieldErrors per-field detail; present only for validation failures
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ErrorResponse(
        Instant timestamp,
        int status,
        String error,
        String message,
        String path,
        String traceId,
        List<FieldErrorItem> fieldErrors) {

    public static ErrorResponse of(ErrorCode code, String message, String path, String traceId) {
        return of(code, message, path, traceId, null);
    }

    public static ErrorResponse of(
            ErrorCode code,
            String message,
            String path,
            String traceId,
            List<FieldErrorItem> fieldErrors) {
        List<FieldErrorItem> details =
                fieldErrors == null || fieldErrors.isEmpty() ? null : List.copyOf(fieldErrors);
        return new ErrorResponse(
                Instant.now(), code.getStatus().value(), code.name(), message, path, traceId, details);
    }
}
