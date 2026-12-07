package com.nextroundprep.document.dto;

import com.nextroundprep.document.entity.JobDescription;
import com.nextroundprep.document.entity.JobDescriptionSkill;
import com.nextroundprep.document.entity.JobDescriptionSource;
import com.nextroundprep.document.entity.ParseStatus;
import com.nextroundprep.document.entity.SkillImportance;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** A stored job description. The raw text is only returned on the detail view. */
public record JobDescriptionResponse(
        UUID id,
        String title,
        String company,
        JobDescriptionSource sourceType,
        ParseStatus parseStatus,
        String parseError,
        UUID jobRoleId,
        String jobRoleTitle,
        Integer minExperienceMonths,
        Integer maxExperienceMonths,
        boolean shared,
        boolean owned,
        Instant createdAt,
        String rawText,
        List<MatchedSkill> skills) {

    /** A skill the parser found in the description. */
    public record MatchedSkill(
            UUID id,
            UUID skillId,
            String skillName,
            String rawLabel,
            SkillImportance importance,
            BigDecimal confidence,
            boolean confirmed) {

        static MatchedSkill from(JobDescriptionSkill skill) {
            return new MatchedSkill(
                    skill.getId(),
                    skill.getSkill() == null ? null : skill.getSkill().getId(),
                    skill.getSkill() == null ? null : skill.getSkill().getName(),
                    skill.getRawLabel(),
                    skill.getImportance(),
                    skill.getConfidence(),
                    skill.isConfirmed());
        }
    }

    public static JobDescriptionResponse summary(JobDescription jd, UUID viewerId) {
        return build(jd, viewerId, false);
    }

    public static JobDescriptionResponse detail(JobDescription jd, UUID viewerId) {
        return build(jd, viewerId, true);
    }

    private static JobDescriptionResponse build(
            JobDescription jd, UUID viewerId, boolean includeText) {
        return new JobDescriptionResponse(
                jd.getId(),
                jd.getTitle(),
                jd.getCompany(),
                jd.getSourceType(),
                jd.getParseStatus(),
                jd.getParseError(),
                jd.getJobRole() == null ? null : jd.getJobRole().getId(),
                jd.getJobRole() == null ? null : jd.getJobRole().getTitle(),
                jd.getMinExperienceMonths(),
                jd.getMaxExperienceMonths(),
                jd.isShared(),
                viewerId != null && jd.isOwnedBy(viewerId),
                jd.getCreatedAt(),
                includeText ? jd.getRawText() : null,
                includeText ? jd.getSkills().stream().map(MatchedSkill::from).toList() : null);
    }
}
