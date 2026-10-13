package com.nextroundprep.catalog.dto;

import com.nextroundprep.catalog.entity.JobFamily;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.UUID;

@Schema(description = "A broad discipline grouping job roles")
public record JobFamilyResponse(
        UUID id,
        String code,
        String name,
        String description,
        int displayOrder,
        boolean active,
        Instant createdAt) {

    public static JobFamilyResponse from(JobFamily entity) {
        return new JobFamilyResponse(
                entity.getId(),
                entity.getCode(),
                entity.getName(),
                entity.getDescription(),
                entity.getDisplayOrder(),
                entity.isActive(),
                entity.getCreatedAt());
    }
}
