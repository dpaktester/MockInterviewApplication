package com.nextroundprep.common.error;

import org.springframework.http.HttpStatus;

/**
 * The closed set of machine-readable error codes returned in the {@code error}
 * field of {@link ErrorResponse}.
 *
 * <p>These values are part of the public API contract documented in
 * {@code docs/api-documentation.md}: clients branch on them, so a code may be
 * added but never renamed or repurposed.
 */
public enum ErrorCode {

    /** Request body or parameters failed bean validation. */
    VALIDATION_FAILED(HttpStatus.BAD_REQUEST),

    /** Body could not be parsed, or a path/query value had the wrong type. */
    MALFORMED_REQUEST(HttpStatus.BAD_REQUEST),

    /** Missing, expired or otherwise invalid access token. */
    UNAUTHENTICATED(HttpStatus.UNAUTHORIZED),

    /** Authenticated, but the role is not permitted to perform the action. */
    FORBIDDEN(HttpStatus.FORBIDDEN),

    /**
     * Resource does not exist, or is not visible to the caller.
     *
     * <p>Deliberately also used for resources the caller may not access, so the
     * API never confirms the existence of another user's data.
     */
    NOT_FOUND(HttpStatus.NOT_FOUND),

    /** State conflict, for example submitting an already-finished assessment. */
    CONFLICT(HttpStatus.CONFLICT),

    /** An equivalent question already exists in the same skill area. */
    DUPLICATE_QUESTION(HttpStatus.CONFLICT),

    /**
     * The question bank cannot satisfy a requested interview configuration.
     *
     * <p>Distinct from {@link #CONFLICT} so the UI can offer the specific
     * remedy — widen the skills, or add questions — instead of a generic
     * failure message.
     */
    NO_QUESTIONS_AVAILABLE(HttpStatus.CONFLICT),

    /** Upload or source submission exceeds the configured limit. */
    PAYLOAD_TOO_LARGE(HttpStatus.PAYLOAD_TOO_LARGE),

    /** Unsupported upload or import format. */
    UNSUPPORTED_MEDIA_TYPE(HttpStatus.UNSUPPORTED_MEDIA_TYPE),

    /** A referenced id (skill, role, band, ...) does not resolve. */
    UNKNOWN_REFERENCE(HttpStatus.UNPROCESSABLE_ENTITY),

    /** Code execution was requested but no runner is configured or reachable. */
    RUNNER_NOT_CONFIGURED(HttpStatus.UNPROCESSABLE_ENTITY),

    /** Too many requests; the response carries a {@code Retry-After} header. */
    RATE_LIMITED(HttpStatus.TOO_MANY_REQUESTS),

    /** Unexpected failure. The {@code traceId} correlates to the server log. */
    INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR),

    /** A healthy-but-temporarily-unavailable downstream dependency. */
    SERVICE_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE);

    private final HttpStatus status;

    ErrorCode(HttpStatus status) {
        this.status = status;
    }

    public HttpStatus getStatus() {
        return status;
    }
}
