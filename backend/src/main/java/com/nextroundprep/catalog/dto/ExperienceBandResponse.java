package com.nextroundprep.catalog.dto;

import com.nextroundprep.catalog.entity.ExperienceBand;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.UUID;

@Schema(
        description =
                "A seniority bracket. Covers minMonths <= total < maxMonths; a null maxMonths is open-ended.")
public record ExperienceBandResponse(
        UUID id,
        String code,
        String name,
        String seniorityLabel,
        String description,
        int minMonths,
        Integer maxMonths,
        int displayOrder,
        boolean active) {

    public static ExperienceBandResponse from(ExperienceBand entity) {
        return new ExperienceBandResponse(
                entity.getId(),
                entity.getCode(),
                entity.getName(),
                entity.getSeniorityLabel(),
                entity.getDescription(),
                entity.getMinMonths(),
                entity.getMaxMonths(),
                entity.getDisplayOrder(),
                entity.isActive());
    }
}
