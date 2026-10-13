package com.nextroundprep.candidate.dto;

import com.nextroundprep.catalog.entity.ProficiencyLevel;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.util.UUID;

@Schema(description = "A skill the candidate claims, with their own assessment of it")
public record CandidateSkillRequest(
        @NotNull UUID skillId,
        @NotNull ProficiencyLevel proficiency,
        @DecimalMin("0.0") @DecimalMax("60.0") BigDecimal yearsExperience,
        @Min(1) @Max(5) Integer selfRating,
        Boolean focus) {}
