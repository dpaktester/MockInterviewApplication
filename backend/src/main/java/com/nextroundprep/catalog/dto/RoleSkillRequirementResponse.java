package com.nextroundprep.catalog.dto;

import com.nextroundprep.catalog.entity.ProficiencyLevel;
import com.nextroundprep.catalog.entity.RoleSkillRequirement;
import com.nextroundprep.catalog.entity.SkillImportance;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.util.UUID;

@Schema(description = "A skill a job role requires, and how much of it")
public record RoleSkillRequirementResponse(
        UUID id,
        UUID jobRoleId,
        UUID skillId,
        String skillCode,
        String skillName,
        SkillImportance importance,
        ProficiencyLevel minProficiency,
        int minExperienceMonths,
        Integer maxExperienceMonths,
        BigDecimal weight) {

    public static RoleSkillRequirementResponse from(RoleSkillRequirement entity) {
        return new RoleSkillRequirementResponse(
                entity.getId(),
                entity.getJobRole().getId(),
                entity.getSkill().getId(),
                entity.getSkill().getCode(),
                entity.getSkill().getName(),
                entity.getImportance(),
                entity.getMinProficiency(),
                entity.getMinExperienceMonths(),
                entity.getMaxExperienceMonths(),
                entity.getWeight());
    }
}
