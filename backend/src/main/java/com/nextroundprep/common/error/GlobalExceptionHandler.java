package com.nextroundprep.common.error;

import com.nextroundprep.common.exception.ApiException;
import com.nextroundprep.common.exception.RateLimitedException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.servlet.NoHandlerFoundException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

/**
 * Translates every exception that escapes a controller into the single {@link
 * ErrorResponse} shape documented in {@code docs/api-documentation.md}.
 *
 * <p>Two rules drive the design:
 *
 * <ol>
 *   <li><b>Nothing internal leaks.</b> Only deliberate {@link ApiException}
 *       messages are echoed to the client. Everything else is reported as a
 *       generic {@code INTERNAL_ERROR} and the real detail goes to the log,
 *       joined to the response by {@code traceId}. A raw exception message can
 *       easily contain a SQL fragment, a file path or a class name.
 *   <li><b>Validation detail is structured.</b> Field errors are returned as a
 *       list rather than concatenated into one string, so the frontend can
 *       attach each message to the right input.
 * </ol>
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    private final TraceIdProvider traceIdProvider;

    public GlobalExceptionHandler(TraceIdProvider traceIdProvider) {
        this.traceIdProvider = traceIdProvider;
    }

    /** Deliberate application failures: the message is author-controlled and safe to return. */
    @ExceptionHandler(ApiException.class)
    public ResponseEntity<ErrorResponse> handleApiException(ApiException ex, HttpServletRequest request) {
        ErrorCode code = ex.getErrorCode();
        String traceId = traceIdProvider.currentTraceId();

        // Server-side faults deserve a stack-free warning with context; client
        // faults are ordinary traffic and stay at debug to keep logs useful.
        if (code.getStatus().is5xxServerError()) {
            log.warn("{} at {} [traceId={}]: {}", code, request.getRequestURI(), traceId, ex.getMessage());
        } else {
            log.debug("{} at {} [traceId={}]: {}", code, request.getRequestURI(), traceId, ex.getMessage());
        }

        ErrorResponse body =
                ErrorResponse.of(code, ex.getMessage(), request.getRequestURI(), traceId, ex.getFieldErrors());

        ResponseEntity.BodyBuilder response = ResponseEntity.status(code.getStatus());
        if (ex instanceof RateLimitedException rateLimited) {
            response.header(HttpHeaders.RETRY_AFTER, Long.toString(rateLimited.getRetryAfterSeconds()));
        }
        return response.body(body);
    }

    /** {@code @Valid} failure on a request body. */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> handleBodyValidation(
            MethodArgumentNotValidException ex, HttpServletRequest request) {

        List<FieldErrorItem> fieldErrors = new ArrayList<>();
        for (FieldError error : ex.getBindingResult().getFieldErrors()) {
            fieldErrors.add(new FieldErrorItem(error.getField(), messageOf(error)));
        }
        ex.getBindingResult()
                .getGlobalErrors()
                .forEach(
                        error ->
                                fieldErrors.add(
                                        new FieldErrorItem(
                                                error.getObjectName(),
                                                error.getDefaultMessage() == null
                                                        ? "is invalid"
                                                        : error.getDefaultMessage())));

        // Stable ordering: the same bad payload should produce byte-identical
        // output, which makes the response assertable in tests.
        fieldErrors.sort(Comparator.comparing(FieldErrorItem::field).thenComparing(FieldErrorItem::message));

        return build(ErrorCode.VALIDATION_FAILED, "Request validation failed", request, fieldErrors);
    }

    /** {@code @Validated} failure on a path variable, request param or method argument. */
    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ErrorResponse> handleConstraintViolation(
            ConstraintViolationException ex, HttpServletRequest request) {

        List<FieldErrorItem> fieldErrors = new ArrayList<>();
        for (ConstraintViolation<?> violation : ex.getConstraintViolations()) {
            String path = violation.getPropertyPath() == null ? "" : violation.getPropertyPath().toString();
            // Property paths arrive as "method.argument"; the caller only knows
            // the argument name, so drop the method prefix.
            int lastDot = path.lastIndexOf('.');
            fieldErrors.add(
                    new FieldErrorItem(lastDot >= 0 ? path.substring(lastDot + 1) : path, violation.getMessage()));
        }
        fieldErrors.sort(Comparator.comparing(FieldErrorItem::field).thenComparing(FieldErrorItem::message));

        return build(ErrorCode.VALIDATION_FAILED, "Request validation failed", request, fieldErrors);
    }

    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<ErrorResponse> handleMissingParameter(
            MissingServletRequestParameterException ex, HttpServletRequest request) {
        return build(
                ErrorCode.VALIDATION_FAILED,
                "Request validation failed",
                request,
                List.of(new FieldErrorItem(ex.getParameterName(), "is required")));
    }

    /**
     * A path or query value could not be converted — most often an unparseable
     * UUID or a string that is not a member of a target enum.
     */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ErrorResponse> handleTypeMismatch(
            MethodArgumentTypeMismatchException ex, HttpServletRequest request) {

        Class<?> required = ex.getRequiredType();
        String detail = "is not a valid value";
        if (required != null && required.isEnum()) {
            // Naming the permitted values is genuinely useful and leaks nothing:
            // the enum is already part of the published API contract.
            detail =
                    "must be one of "
                            + String.join(
                                    ", ",
                                    java.util.Arrays.stream(required.getEnumConstants())
                                            .map(String::valueOf)
                                            .toList());
        } else if (required == java.util.UUID.class) {
            detail = "must be a valid UUID";
        }
        return build(
                ErrorCode.VALIDATION_FAILED,
                "Request validation failed",
                request,
                List.of(new FieldErrorItem(ex.getName(), detail)));
    }

    /** Body was absent, truncated, or not valid JSON. */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErrorResponse> handleUnreadableBody(
            HttpMessageNotReadableException ex, HttpServletRequest request) {
        // The Jackson message names internal classes and echoes payload
        // fragments, so it is logged rather than returned.
        log.debug("Unreadable request body at {}: {}", request.getRequestURI(), ex.getMessage());
        return build(ErrorCode.MALFORMED_REQUEST, "Request body could not be parsed", request, null);
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<ErrorResponse> handleUnsupportedMediaType(
            HttpMediaTypeNotSupportedException ex, HttpServletRequest request) {
        return build(ErrorCode.UNSUPPORTED_MEDIA_TYPE, "Unsupported content type", request, null);
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<ErrorResponse> handleUploadTooLarge(
            MaxUploadSizeExceededException ex, HttpServletRequest request) {
        return build(ErrorCode.PAYLOAD_TOO_LARGE, "Upload exceeds the maximum allowed size", request, null);
    }

    /**
     * Spring Security's own refusal.
     *
     * <p>Reached only for role-level denials. Ownership checks live in services
     * and throw {@code NotFoundException}, so this never reveals that someone
     * else's resource exists.
     */
    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ErrorResponse> handleAccessDenied(
            AccessDeniedException ex, HttpServletRequest request) {
        return build(ErrorCode.FORBIDDEN, "You are not permitted to perform this action", request, null);
    }

    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<ErrorResponse> handleAuthentication(
            AuthenticationException ex, HttpServletRequest request) {
        // BadCredentialsException reaches here too. Its message is already
        // deliberately uniform ("Invalid email or password"), so it is safe to
        // pass through and is more useful than a generic prompt.
        String message =
                ex instanceof org.springframework.security.authentication.BadCredentialsException
                        ? ex.getMessage()
                        : "Authentication is required";
        return build(ErrorCode.UNAUTHENTICATED, message, request, null);
    }

    /** A refresh token that was unknown, expired or already revoked. */
    @ExceptionHandler(com.nextroundprep.security.service.RefreshTokenService.InvalidRefreshTokenException.class)
    public ResponseEntity<ErrorResponse> handleInvalidRefreshToken(
            com.nextroundprep.security.service.RefreshTokenService.InvalidRefreshTokenException ex,
            HttpServletRequest request) {
        // Always the same message, whichever of the three it was: the
        // difference is useful only to someone probing stolen tokens.
        return build(ErrorCode.UNAUTHENTICATED, "Session has expired. Please sign in again.", request, null);
    }

    /** Login attempted against an account that is temporarily locked out. */
    @ExceptionHandler(com.nextroundprep.security.service.AuthService.AccountLockedException.class)
    public ResponseEntity<ErrorResponse> handleAccountLocked(
            com.nextroundprep.security.service.AuthService.AccountLockedException ex,
            HttpServletRequest request) {
        return build(ErrorCode.UNAUTHENTICATED, ex.getMessage(), request, null);
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ErrorResponse> handleMethodNotSupported(
            HttpRequestMethodNotSupportedException ex, HttpServletRequest request) {
        // Reported as 404 rather than 405 so probing for hidden verbs on a URL
        // does not map out the API surface.
        return build(ErrorCode.NOT_FOUND, "Resource not found", request, null);
    }

    @ExceptionHandler({NoHandlerFoundException.class, NoResourceFoundException.class})
    public ResponseEntity<ErrorResponse> handleNoHandler(Exception ex, HttpServletRequest request) {
        return build(ErrorCode.NOT_FOUND, "Resource not found", request, null);
    }

    /** Last resort. The real cause is logged in full; the client gets a trace id. */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleUnexpected(Exception ex, HttpServletRequest request) {
        String traceId = traceIdProvider.currentTraceId();
        log.error("Unhandled exception at {} [traceId={}]", request.getRequestURI(), traceId, ex);
        return ResponseEntity.status(ErrorCode.INTERNAL_ERROR.getStatus())
                .body(
                        ErrorResponse.of(
                                ErrorCode.INTERNAL_ERROR,
                                "An unexpected error occurred",
                                request.getRequestURI(),
                                traceId));
    }

    private ResponseEntity<ErrorResponse> build(
            ErrorCode code, String message, HttpServletRequest request, List<FieldErrorItem> fieldErrors) {
        return ResponseEntity.status(code.getStatus())
                .body(
                        ErrorResponse.of(
                                code,
                                message,
                                request.getRequestURI(),
                                traceIdProvider.currentTraceId(),
                                fieldErrors));
    }

    private static String messageOf(FieldError error) {
        return error.getDefaultMessage() == null ? "is invalid" : error.getDefaultMessage();
    }
}
