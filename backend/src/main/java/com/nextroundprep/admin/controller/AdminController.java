package com.nextroundprep.admin.controller;

import com.nextroundprep.admin.dto.PlatformStatsResponse;
import com.nextroundprep.admin.service.PlatformStatsService;
import com.nextroundprep.audit.dto.AuditEventResponse;
import com.nextroundprep.audit.repository.AuditEventRepository;
import com.nextroundprep.common.dto.PageResponse;
import com.nextroundprep.common.dto.PageableFactory;
import com.nextroundprep.security.AppUserPrincipal;
import com.nextroundprep.settings.dto.SettingResponse;
import com.nextroundprep.settings.dto.SettingUpdateRequest;
import com.nextroundprep.settings.service.SettingsService;
import jakarta.validation.Valid;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * The administrator surface: platform statistics, the audit log viewer and
 * runtime settings (spec 12, pages 22, 27 and 28).
 *
 * <p>Every method is administrator-only. These endpoints are grouped on one
 * controller precisely so that restriction is visible in one place rather
 * than re-derived per module.
 */
@RestController
@RequestMapping("/api/v1/admin")
@PreAuthorize("hasRole('ADMIN')")
public class AdminController {

    private static final Set<String> AUDIT_SORTS = Set.of("createdAt", "eventType");

    private final PlatformStatsService stats;
    private final AuditEventRepository auditEvents;
    private final SettingsService settings;

    public AdminController(
            PlatformStatsService stats,
            AuditEventRepository auditEvents,
            SettingsService settings) {
        this.stats = stats;
        this.auditEvents = auditEvents;
        this.settings = settings;
    }

    @GetMapping("/stats")
    public PlatformStatsResponse stats() {
        return stats.snapshot();
    }

    @GetMapping("/audit-events")
    public PageResponse<AuditEventResponse> auditEvents(
            @RequestParam(required = false) String eventType,
            @RequestParam(required = false) String resourceType,
            @RequestParam(required = false) UUID actorUserId,
            @RequestParam(required = false) Instant from,
            @RequestParam(required = false) Instant to,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String[] sort) {

        Pageable pageable =
                PageableFactory.of(
                        page, size, sort, AUDIT_SORTS, Sort.by("createdAt").descending());
        return PageResponse.from(
                auditEvents
                        .search(blankToNull(eventType), blankToNull(resourceType), actorUserId, from, to, pageable)
                        .map(AuditEventResponse::from));
    }

    /** The distinct event types present, for the viewer's filter dropdown. */
    @GetMapping("/audit-events/types")
    public List<String> auditEventTypes() {
        return auditEvents.distinctEventTypes();
    }

    @GetMapping("/settings")
    public List<SettingResponse> settings(@RequestParam(required = false) String category) {
        return settings.list(category);
    }

    @GetMapping("/settings/{key}")
    public SettingResponse setting(@PathVariable String key) {
        return settings.get(key);
    }

    @PutMapping("/settings/{key}")
    public SettingResponse updateSetting(
            @AuthenticationPrincipal AppUserPrincipal principal,
            @PathVariable String key,
            @Valid @RequestBody SettingUpdateRequest request) {
        return settings.update(key, request, principal);
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
