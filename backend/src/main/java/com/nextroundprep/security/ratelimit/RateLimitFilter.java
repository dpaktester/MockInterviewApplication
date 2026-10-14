package com.nextroundprep.security.ratelimit;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nextroundprep.common.error.ErrorCode;
import com.nextroundprep.common.error.ErrorResponse;
import com.nextroundprep.common.error.TraceIdProvider;
import com.nextroundprep.config.RateLimitProperties;
import com.nextroundprep.security.AppUserPrincipal;
import com.nextroundprep.security.ratelimit.RateLimiter.Bucket;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Applies {@link RateLimiter} to every API request (spec 16).
 *
 * <p>Registered after authentication so an authenticated caller is counted by
 * user id rather than by address: one abusive account must not consume a
 * shared office IP's allowance, and switching address must not reset the
 * count.
 *
 * <p>Refusals are written here rather than thrown, because a filter's
 * exception never reaches {@code GlobalExceptionHandler}. The body is the
 * same {@code ErrorResponse} shape as every other error.
 */
@Component
@Order(RateLimitFilter.ORDER)
public class RateLimitFilter extends OncePerRequestFilter {

    /** After Spring Security's chain, so the principal is populated. */
    public static final int ORDER = org.springframework.core.Ordered.LOWEST_PRECEDENCE - 100;

    private static final String AUTH_PREFIX = "/api/v1/auth/";
    private static final String API_PREFIX = "/api/";

    private final RateLimiter limiter;
    private final RateLimitProperties properties;
    private final ObjectMapper objectMapper;
    private final TraceIdProvider traceIdProvider;

    public RateLimitFilter(
            RateLimiter limiter,
            RateLimitProperties properties,
            ObjectMapper objectMapper,
            TraceIdProvider traceIdProvider) {
        this.limiter = limiter;
        this.properties = properties;
        this.objectMapper = objectMapper;
        this.traceIdProvider = traceIdProvider;
    }

    /** Only the API is limited; health probes and static assets are not. */
    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !request.getRequestURI().startsWith(API_PREFIX)
                || "OPTIONS".equalsIgnoreCase(request.getMethod());
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {

        Bucket bucket = bucketFor(request);
        RateLimiter.Decision decision = limiter.check(bucket, callerKey(request));

        if (decision.allowed()) {
            chain.doFilter(request, response);
            return;
        }
        refuse(request, response, decision.retryAfterSeconds());
    }

    private Bucket bucketFor(HttpServletRequest request) {
        String path = request.getRequestURI();
        if (path.startsWith(AUTH_PREFIX)) {
            return Bucket.AUTH;
        }
        if (path.startsWith("/api/v1/coding/")
                && (path.endsWith("/run") || path.endsWith("/submit"))) {
            return Bucket.CODE_RUN;
        }
        return Bucket.API;
    }

    /**
     * Identifies the caller: the user id when authenticated, otherwise the
     * client address.
     */
    private String callerKey(HttpServletRequest request) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null
                && authentication.isAuthenticated()
                && authentication.getPrincipal() instanceof AppUserPrincipal principal) {
            return "user:" + principal.id();
        }
        return "ip:" + clientAddress(request);
    }

    private String clientAddress(HttpServletRequest request) {
        if (properties.isTrustForwardedFor()) {
            String forwarded = request.getHeader("X-Forwarded-For");
            if (forwarded != null && !forwarded.isBlank()) {
                // Leftmost entry is the originating client; the rest are proxies.
                int comma = forwarded.indexOf(',');
                return (comma < 0 ? forwarded : forwarded.substring(0, comma)).trim();
            }
        }
        String remote = request.getRemoteAddr();
        return remote == null ? "unknown" : remote;
    }

    private void refuse(
            HttpServletRequest request, HttpServletResponse response, long retryAfterSeconds)
            throws IOException {

        if (response.isCommitted()) {
            return;
        }
        response.setStatus(ErrorCode.RATE_LIMITED.getStatus().value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        response.setHeader(HttpHeaders.RETRY_AFTER, Long.toString(retryAfterSeconds));

        ErrorResponse body =
                ErrorResponse.of(
                        ErrorCode.RATE_LIMITED,
                        "Too many requests. Try again in " + retryAfterSeconds + " seconds.",
                        request.getRequestURI(),
                        traceIdProvider.currentTraceId());
        objectMapper.writeValue(response.getOutputStream(), body);
    }
}
