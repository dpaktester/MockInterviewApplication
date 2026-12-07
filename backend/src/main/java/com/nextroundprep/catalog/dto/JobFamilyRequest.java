package com.nextroundprep.catalog.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Create/update payload for a job family.
 *
 * <p>{@code code} is constrained to upper snake case because it is a stable
 * machine identifier referenced by CSV imports and seed data; allowing spaces
 * or case variation would make those references ambiguous.
 */
@Schema(description = "Create or update a job family")
public record JobFamilyRequest(
        @NotBlank
                @Size(max = 60)
                @Pattern(
                        regexp = "^[A-Z][A-Z0-9_]*$",
                        message = "must be upper snake case, e.g. SOFTWARE_ENGINEERING")
                String code,
        @NotBlank @Size(max = 150) String name,
        @Size(max = 1000) String description,
        Integer displayOrder,
        Boolean active) {}
