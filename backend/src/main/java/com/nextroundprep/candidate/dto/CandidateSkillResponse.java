package com.nextroundprep.candidate.dto;

import com.nextroundprep.candidate.entity.CandidateSkill;
import com.nextroundprep.catalog.entity.ProficiencyLevel;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.util.UUID;

@Schema(description = "A claimed skill as stored")
public record CandidateSkillResponse(
        UUID skillId,
        String skillCode,
        String skillName,
        String categoryName,
        ProficiencyLevel proficiency,
        BigDecimal yearsExperience,
        Integer selfRating,
        boolean focus) {

    public static CandidateSkillResponse from(CandidateSkill entity) {
        return new CandidateSkillResponse(
                entity.getSkill().getId(),
                entity.getSkill().getCode(),
                entity.getSkill().getName(),
                entity.getSkill().getCategory().getName(),
                entity.getProficiency(),
                entity.getYearsExperience(),
                entity.getSelfRating(),
                entity.isFocus());
    }
}
