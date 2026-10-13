package com.nextroundprep.catalog.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.UUID;

@Schema(description = "Create or update a job role")
public record JobRoleRequest(
        @NotNull UUID jobFamilyId,
        @NotBlank
                @Size(max = 80)
                @Pattern(
                        regexp = "^[A-Z][A-Z0-9_]*$",
                        message = "must be upper snake case, e.g. BACKEND_ENGINEER")
                String code,
        @NotBlank @Size(max = 150) String title,
        @Size(max = 1000) String description,
        Integer displayOrder,
        Boolean active) {}
