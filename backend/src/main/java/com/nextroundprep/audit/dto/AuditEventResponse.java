package com.nextroundprep.audit.dto;

import com.nextroundprep.audit.entity.AuditEvent;
import java.time.Instant;
import java.util.UUID;

/** One row in the audit-log viewer. */
public record AuditEventResponse(
        UUID id,
        UUID actorUserId,
        String actorEmail,
        String eventType,
        String resourceType,
        String resourceId,
        String outcome,
        String ipAddress,
        String userAgent,
        String details,
        Instant createdAt) {

    public static AuditEventResponse from(AuditEvent event) {
        return new AuditEventResponse(
                event.getId(),
                event.getActorUserId(),
                event.getActorEmail(),
                event.getEventType(),
                event.getResourceType(),
                event.getResourceId(),
                event.getOutcome().name(),
                event.getIpAddress(),
                event.getUserAgent(),
                event.getDetailsJson(),
                event.getCreatedAt());
    }
}
