package com.nextroundprep.document.dto;

import com.nextroundprep.document.entity.ParsedResumeSkill;
import java.math.BigDecimal;
import java.util.UUID;

/**
 * One skill the parser proposes, as shown in the wizard's confirmation step.
 *
 * <p>Carries the evidence snippet so the candidate can see <em>why</em> it was
 * suggested; a list of bare skill names invites reflexive "select all".
 */
public record ParsedSkillResponse(
        UUID id,
        UUID skillId,
        String skillName,
        String rawLabel,
        BigDecimal confidence,
        String evidenceSnippet,
        boolean confirmed,
        boolean rejected) {

    public static ParsedSkillResponse from(ParsedResumeSkill skill) {
        return new ParsedSkillResponse(
                skill.getId(),
                skill.getSkill() == null ? null : skill.getSkill().getId(),
                skill.getSkill() == null ? null : skill.getSkill().getName(),
                skill.getRawLabel(),
                skill.getConfidence(),
                skill.getEvidenceSnippet(),
                skill.isConfirmed(),
                skill.isRejected());
    }
}
