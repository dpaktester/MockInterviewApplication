package com.nextroundprep.catalog.dto;

import com.nextroundprep.catalog.entity.ProficiencyLevel;
import com.nextroundprep.catalog.entity.SkillImportance;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.util.UUID;

/**
 * Attaches a skill to a job role.
 *
 * <p>The experience window uses the same half-open convention as experience
 * bands: {@code min <= total < max}, with a null max meaning open-ended.
 */
@Schema(description = "Attach a skill to a job role")
public record RoleSkillRequirementRequest(
        @NotNull UUID skillId,
        SkillImportance importance,
        ProficiencyLevel minProficiency,
        @Min(0) @Max(720) Integer minExperienceMonths,
        @Min(0) @Max(720) Integer maxExperienceMonths,
        @Schema(description = "Relative share of the question budget; normalised at scoring time")
                @DecimalMin("0.01")
                @DecimalMax("999.99")
                @Digits(integer = 3, fraction = 2)
                BigDecimal weight) {}
