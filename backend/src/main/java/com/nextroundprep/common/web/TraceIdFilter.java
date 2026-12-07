package com.nextroundprep.common.web;

import com.nextroundprep.common.error.TraceIdProvider;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Stamps every request with a correlation id, exposed to the client as the
 * {@code X-Trace-Id} response header and to the logs through the MDC.
 *
 * <p>Runs ahead of security so that authentication failures are correlated
 * too — those are exactly the requests an operator most often needs to trace.
 *
 * <p>An inbound {@code X-Trace-Id} is honoured so a trace can span the
 * frontend and the API, but it is sanitised first: the value reaches both the
 * log file and a response header, so accepting it verbatim would allow log
 * forging via newline injection and header splitting.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class TraceIdFilter extends OncePerRequestFilter {

    public static final String TRACE_ID_HEADER = "X-Trace-Id";

    private static final int MAX_TRACE_ID_LENGTH = 64;

    @Override
    protected void doFilterInternal(
            HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {

        String traceId = sanitize(request.getHeader(TRACE_ID_HEADER));
        if (traceId == null) {
            traceId = TraceIdProvider.newTraceId();
        }

        MDC.put(TraceIdProvider.TRACE_ID_KEY, traceId);
        response.setHeader(TRACE_ID_HEADER, traceId);
        try {
            filterChain.doFilter(request, response);
        } finally {
            // Threads are pooled: a leftover id would mislabel the next request.
            MDC.remove(TraceIdProvider.TRACE_ID_KEY);
        }
    }

    /** Accepts only short hex/dash tokens; anything else is discarded rather than cleaned. */
    private static String sanitize(String candidate) {
        if (candidate == null || candidate.isBlank() || candidate.length() > MAX_TRACE_ID_LENGTH) {
            return null;
        }
        for (int i = 0; i < candidate.length(); i++) {
            char c = candidate.charAt(i);
            boolean allowed =
                    (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') || (c >= '0' && c <= '9') || c == '-';
            if (!allowed) {
                return null;
            }
        }
        return candidate;
    }
}
