package com.nextroundprep.question.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

@Schema(description = "Bank-wide coverage against the per-skill question targets")
public record CoverageReportResponse(
        long totalApproved,
        long totalPendingReview,
        long totalTarget,
        int skillsMeetingTarget,
        int skillsTracked,
        List<SkillCoverageResponse> skills) {}
