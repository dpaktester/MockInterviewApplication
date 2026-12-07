package com.nextroundprep.catalog.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

@Schema(description = "Create or update a skill category")
public record SkillCategoryRequest(
        @NotBlank
                @Size(max = 60)
                @Pattern(regexp = "^[A-Z][A-Z0-9_]*$", message = "must be upper snake case, e.g. DATABASES")
                String code,
        @NotBlank @Size(max = 150) String name,
        @Size(max = 1000) String description,
        Integer displayOrder,
        Boolean active) {}
