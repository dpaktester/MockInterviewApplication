package com.nextroundprep.catalog.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;

@Schema(description = "Create or update a skill")
public record SkillRequest(
        @NotNull UUID categoryId,
        @NotBlank
                @Size(max = 80)
                @Pattern(regexp = "^[A-Z][A-Z0-9_]*$", message = "must be upper snake case, e.g. JAVA")
                String code,
        @NotBlank @Size(max = 150) String name,
        @Size(max = 1000) String description,
        @Schema(description = "Question-bank target used by the coverage report")
                @Min(1)
                @Max(100000)
                Integer targetQuestionCount,
        Integer displayOrder,
        Boolean active,
        @Schema(description = "Alternate spellings; replaces the existing set in full")
                List<@NotBlank @Size(max = 120) String> aliases) {}
