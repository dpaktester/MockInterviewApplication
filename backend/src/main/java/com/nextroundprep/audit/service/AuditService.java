package com.nextroundprep.audit.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nextroundprep.audit.entity.AuditEvent;
import com.nextroundprep.audit.entity.AuditOutcome;
import com.nextroundprep.audit.repository.AuditEventRepository;
import com.nextroundprep.security.AppUserPrincipal;
import jakarta.servlet.http.HttpServletRequest;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * Records sensitive administrative actions (spec 16).
 *
 * <p>Two properties matter more than completeness here. First, writing an
 * audit row must never break the action being audited — the write runs in its
 * own transaction and swallows failures into the application log, because
 * losing an audit row is bad but failing a password reset because the audit
 * table is full is worse. Second, the detail map is redacted against a
 * deny-list before it is serialised, so a caller cannot accidentally
 * persist a password, token or answer key by passing the whole request
 * object.
 */
@Service
public class AuditService {

    private static final Logger log = LoggerFactory.getLogger(AuditService.class);

    /**
     * Key fragments that must never reach the audit table.
     *
     * <p>Matched as substrings of the lower-cased key, so {@code newPassword},
     * {@code password_confirmation} and {@code refreshToken} are all caught
     * without enumerating every field name in the application.
     */
    private static final Set<String> REDACTED_FRAGMENTS =
            Set.of(
                    "password",
                    "secret",
                    "token",
                    "credential",
                    "apikey",
                    "api_key",
                    "authorization",
                    "cookie",
                    "hiddentest",
                    "hidden_test",
                    "expectedoutput",
                    "expected_output",
                    "answerkey",
                    "answer_key",
                    "correctoption",
                    "correct_option",
                    "solution");

    private static final String REDACTED = "[redacted]";
    private static final int MAX_VALUE_LENGTH = 500;

    private final AuditEventRepository events;
    private final ObjectMapper objectMapper;

    public AuditService(AuditEventRepository events, ObjectMapper objectMapper) {
        this.events = events;
        this.objectMapper = objectMapper;
    }

    public void success(String eventType, String resourceType, Object resourceId) {
        record(eventType, AuditOutcome.SUCCESS, resourceType, resourceId, Map.of());
    }

    public void success(
            String eventType, String resourceType, Object resourceId, Map<String, ?> details) {
        record(eventType, AuditOutcome.SUCCESS, resourceType, resourceId, details);
    }

    public void denied(String eventType, String resourceType, Object resourceId) {
        record(eventType, AuditOutcome.DENIED, resourceType, resourceId, Map.of());
    }

    public void denied(
            String eventType, String resourceType, Object resourceId, Map<String, ?> details) {
        record(eventType, AuditOutcome.DENIED, resourceType, resourceId, details);
    }

    public void failure(
            String eventType, String resourceType, Object resourceId, Map<String, ?> details) {
        record(eventType, AuditOutcome.FAILURE, resourceType, resourceId, details);
    }

    /**
     * Writes one entry.
     *
     * <p>{@code REQUIRES_NEW} so a rolled-back business transaction still
     * leaves the attempt on record — a denied or failed action is exactly the
     * one worth keeping.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void record(
            String eventType,
            AuditOutcome outcome,
            String resourceType,
            Object resourceId,
            Map<String, ?> details) {

        try {
            AuditEvent event = new AuditEvent(eventType, outcome);
            event.setResourceType(resourceType);
            event.setResourceId(resourceId == null ? null : truncate(resourceId.toString(), 100));

            applyActor(event);
            applyRequestContext(event);

            Map<String, Object> redacted = redact(details);
            if (!redacted.isEmpty()) {
                event.setDetailsJson(objectMapper.writeValueAsString(redacted));
            }
            events.save(event);
        } catch (Exception e) {
            // Deliberately swallowed: auditing must not be able to fail the
            // action it is describing.
            log.warn("Could not write audit event {} ({})", eventType, e.toString());
        }
    }

    /** Records an action on behalf of a known actor, outside a request. */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordAs(
            UUID actorId,
            String actorEmail,
            String eventType,
            AuditOutcome outcome,
            String resourceType,
            Object resourceId,
            Map<String, ?> details) {

        try {
            AuditEvent event = new AuditEvent(eventType, outcome);
            event.setActorUserId(actorId);
            event.setActorEmail(truncate(actorEmail, 255));
            event.setResourceType(resourceType);
            event.setResourceId(resourceId == null ? null : truncate(resourceId.toString(), 100));
            applyRequestContext(event);

            Map<String, Object> redacted = redact(details);
            if (!redacted.isEmpty()) {
                event.setDetailsJson(objectMapper.writeValueAsString(redacted));
            }
            events.save(event);
        } catch (Exception e) {
            log.warn("Could not write audit event {} ({})", eventType, e.toString());
        }
    }

    private void applyActor(AuditEvent event) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null
                && authentication.getPrincipal() instanceof AppUserPrincipal principal) {
            event.setActorUserId(principal.id());
            event.setActorEmail(truncate(principal.email(), 255));
        }
    }

    private void applyRequestContext(AuditEvent event) {
        if (!(RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attrs)) {
            return;
        }
        HttpServletRequest request = attrs.getRequest();
        event.setIpAddress(truncate(request.getRemoteAddr(), 64));
        event.setUserAgent(truncate(request.getHeader("User-Agent"), 400));
    }

    /**
     * Replaces sensitive values and caps long ones.
     *
     * <p>Redaction is by key, not by value inspection: guessing whether a
     * string "looks like" a token is unreliable, whereas a caller naming a
     * field {@code password} is unambiguous.
     */
    Map<String, Object> redact(Map<String, ?> details) {
        Map<String, Object> clean = new LinkedHashMap<>();
        if (details == null) {
            return clean;
        }
        for (Map.Entry<String, ?> entry : details.entrySet()) {
            String key = entry.getKey();
            if (key == null) {
                continue;
            }
            if (isSensitive(key)) {
                clean.put(key, REDACTED);
                continue;
            }
            Object value = entry.getValue();
            if (value instanceof Map<?, ?> nested) {
                @SuppressWarnings("unchecked")
                Map<String, ?> typed = (Map<String, ?>) nested;
                clean.put(key, redact(typed));
            } else if (value instanceof CharSequence text) {
                clean.put(key, truncate(text.toString(), MAX_VALUE_LENGTH));
            } else {
                clean.put(key, value);
            }
        }
        return clean;
    }

    private boolean isSensitive(String key) {
        String normalised = key.toLowerCase(Locale.ROOT);
        for (String fragment : REDACTED_FRAGMENTS) {
            if (normalised.contains(fragment)) {
                return true;
            }
        }
        return false;
    }

    private static String truncate(String value, int max) {
        if (value == null) {
            return null;
        }
        return value.length() <= max ? value : value.substring(0, max);
    }
}
