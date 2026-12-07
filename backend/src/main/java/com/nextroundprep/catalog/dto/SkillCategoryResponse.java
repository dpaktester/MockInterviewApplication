package com.nextroundprep.catalog.dto;

import com.nextroundprep.catalog.entity.SkillCategory;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.UUID;

@Schema(description = "A display grouping for skills")
public record SkillCategoryResponse(
        UUID id, String code, String name, String description, int displayOrder, boolean active) {

    public static SkillCategoryResponse from(SkillCategory entity) {
        return new SkillCategoryResponse(
                entity.getId(),
                entity.getCode(),
                entity.getName(),
                entity.getDescription(),
                entity.getDisplayOrder(),
                entity.isActive());
    }
}
