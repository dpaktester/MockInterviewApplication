package com.nextroundprep.candidate.dto;

import com.nextroundprep.catalog.entity.ProficiencyLevel;
import com.nextroundprep.catalog.entity.SkillImportance;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.UUID;

/**
 * One row of the readiness gap analysis for the candidate's target role.
 *
 * <p>{@code declaredProficiency} is {@code null} when the candidate has not
 * claimed the skill at all, which is the strongest possible gap signal.
 */
@Schema(description = "A target-role requirement measured against what the candidate declared")
public record SkillGapResponse(
        UUID skillId,
        String skillCode,
        String skillName,
        SkillImportance importance,
        ProficiencyLevel requiredProficiency,
        ProficiencyLevel declaredProficiency,
        boolean met) {}
