package com.nextroundprep.common.error;

import java.util.UUID;
import org.slf4j.MDC;
import org.springframework.stereotype.Component;

/**
 * Supplies the correlation id placed in every error response.
 *
 * <p>Prefers the id already in the logging MDC, which {@code
 * TraceIdFilter} populates for the whole request, so the value a caller
 * receives is the same one stamped on the server log lines. Falls back to a
 * fresh id only if called outside a request.
 */
@Component
public class TraceIdProvider {

    /** MDC key, also referenced by the logging pattern in {@code application.yml}. */
    public static final String TRACE_ID_KEY = "traceId";

    public String currentTraceId() {
        String fromMdc = MDC.get(TRACE_ID_KEY);
        return fromMdc != null && !fromMdc.isBlank() ? fromMdc : newTraceId();
    }

    /** A 16-hex-character id, matching the W3C trace-context span format. */
    public static String newTraceId() {
        return UUID.randomUUID().toString().replace("-", "").substring(0, 16);
    }
}
