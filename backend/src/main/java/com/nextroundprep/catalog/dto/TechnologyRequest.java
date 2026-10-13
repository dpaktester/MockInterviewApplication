package com.nextroundprep.catalog.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.UUID;

@Schema(description = "Create or update a technology")
public record TechnologyRequest(
        @NotNull UUID skillId,
        @NotBlank
                @Size(max = 80)
                @Pattern(regexp = "^[A-Z][A-Z0-9_]*$", message = "must be upper snake case, e.g. SPRING_BOOT")
                String code,
        @NotBlank @Size(max = 150) String name,
        @Size(max = 120) String vendor,
        @Size(max = 1000) String description,
        Boolean active) {}
