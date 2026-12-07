package com.nextroundprep.catalog.dto;

import com.nextroundprep.catalog.entity.Technology;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.UUID;

@Schema(description = "A concrete product or framework within a skill")
public record TechnologyResponse(
        UUID id,
        UUID skillId,
        String skillCode,
        String skillName,
        String code,
        String name,
        String vendor,
        String description,
        boolean active) {

    public static TechnologyResponse from(Technology entity) {
        return new TechnologyResponse(
                entity.getId(),
                entity.getSkill().getId(),
                entity.getSkill().getCode(),
                entity.getSkill().getName(),
                entity.getCode(),
                entity.getName(),
                entity.getVendor(),
                entity.getDescription(),
                entity.isActive());
    }
}
