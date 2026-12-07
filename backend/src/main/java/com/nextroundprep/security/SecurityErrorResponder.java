package com.nextroundprep.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nextroundprep.common.error.ErrorCode;
import com.nextroundprep.common.error.ErrorResponse;
import com.nextroundprep.common.error.TraceIdProvider;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;

/**
 * Renders security failures in the same {@link ErrorResponse} shape as every
 * other error.
 *
 * <p>Needed because authentication and authorization failures are produced by
 * the filter chain, before any controller runs, so {@code
 * GlobalExceptionHandler} never sees them. Without this, the API would answer
 * with Spring's default HTML error page for exactly the requests a client most
 * needs to parse.
 */
@Component
public class SecurityErrorResponder implements AuthenticationEntryPoint, AccessDeniedHandler {

    private final ObjectMapper objectMapper;
    private final TraceIdProvider traceIdProvider;

    public SecurityErrorResponder(ObjectMapper objectMapper, TraceIdProvider traceIdProvider) {
        this.objectMapper = objectMapper;
        this.traceIdProvider = traceIdProvider;
    }

    /** No or invalid credentials. */
    @Override
    public void commence(
            HttpServletRequest request, HttpServletResponse response, AuthenticationException authException)
            throws IOException {
        write(request, response, ErrorCode.UNAUTHENTICATED, "Authentication is required");
    }

    /** Authenticated, but the role does not permit the action. */
    @Override
    public void handle(
            HttpServletRequest request, HttpServletResponse response, AccessDeniedException deniedException)
            throws IOException {
        write(request, response, ErrorCode.FORBIDDEN, "You are not permitted to perform this action");
    }

    private void write(
            HttpServletRequest request, HttpServletResponse response, ErrorCode code, String message)
            throws IOException {

        // A committed response means something already started writing; adding
        // another body would corrupt it.
        if (response.isCommitted()) {
            return;
        }
        response.setStatus(code.getStatus().value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");

        ErrorResponse body =
                ErrorResponse.of(code, message, request.getRequestURI(), traceIdProvider.currentTraceId());
        objectMapper.writeValue(response.getOutputStream(), body);
    }
}
