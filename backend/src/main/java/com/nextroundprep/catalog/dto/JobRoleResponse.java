package com.nextroundprep.catalog.dto;

import com.nextroundprep.catalog.entity.JobRole;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.UUID;

@Schema(description = "A specific position within a job family")
public record JobRoleResponse(
        UUID id,
        UUID jobFamilyId,
        String jobFamilyCode,
        String jobFamilyName,
        String code,
        String title,
        String description,
        int displayOrder,
        boolean active) {

    public static JobRoleResponse from(JobRole entity) {
        return new JobRoleResponse(
                entity.getId(),
                entity.getJobFamily().getId(),
                entity.getJobFamily().getCode(),
                entity.getJobFamily().getName(),
                entity.getCode(),
                entity.getTitle(),
                entity.getDescription(),
                entity.getDisplayOrder(),
                entity.isActive());
    }
}
