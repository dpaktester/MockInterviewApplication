package com.nextroundprep.admin.dto;

import java.util.List;
import java.util.Map;

/**
 * The administrator dashboard snapshot (spec 12, page 22).
 *
 * <p>Counts only — no candidate names, no answer content. The dashboard is a
 * health view of the platform, not a back door into interview data.
 */
public record PlatformStatsResponse(
        long totalUsers,
        Map<String, Long> usersByRole,
        long totalQuestions,
        Map<String, Long> questionsByReviewStatus,
        long totalSessions,
        Map<String, Long> sessionsByStatus,
        long completedSessions,
        long totalCodeSubmissions,
        List<SkillCoverageView> weakestCoverage,
        long auditEventsLast24h) {}
