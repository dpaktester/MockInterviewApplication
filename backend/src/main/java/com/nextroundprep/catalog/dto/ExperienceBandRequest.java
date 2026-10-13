package com.nextroundprep.catalog.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

@Schema(description = "Create or update an experience band")
public record ExperienceBandRequest(
        @NotBlank
                @Size(max = 60)
                @Pattern(regexp = "^[A-Z][A-Z0-9_]*$", message = "must be upper snake case, e.g. MID_LEVEL")
                String code,
        @NotBlank @Size(max = 150) String name,
        @NotBlank @Size(max = 120) String seniorityLabel,
        @Size(max = 1000) String description,
        @Schema(description = "Inclusive lower bound, in months") @NotNull @Min(0) @Max(720)
                Integer minMonths,
        @Schema(description = "Exclusive upper bound, in months; omit for open-ended") @Min(1) @Max(720)
                Integer maxMonths,
        Integer displayOrder,
        Boolean active) {}
