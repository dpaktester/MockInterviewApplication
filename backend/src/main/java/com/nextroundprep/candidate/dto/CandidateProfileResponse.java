package com.nextroundprep.candidate.dto;

import com.nextroundprep.candidate.entity.CandidateProfile;
import com.nextroundprep.catalog.dto.ExperienceBandResponse;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import java.util.UUID;

@Schema(description = "Candidate profile as stored, with the band their experience resolves to")
public record CandidateProfileResponse(
        UUID id,
        UUID userId,
        String email,
        String fullName,
        String headline,
        String bio,
        UUID targetJobRoleId,
        String targetJobRoleTitle,
        int experienceYears,
        int experienceMonths,
        int totalExperienceMonths,
        /**
         * The band the stated experience falls into, or {@code null} when no
         * configured band covers it. Advisory only — the spec is explicit that
         * seniority is never inferred from years alone.
         */
        ExperienceBandResponse resolvedBand,
        String targetSeniority,
        String preferredLanguage,
        String targetCompany,
        String industry,
        String location,
        String phone,
        String linkedinUrl,
        String githubUrl,
        boolean onboardingCompleted,
        List<CandidateSkillResponse> skills) {

    public static CandidateProfileResponse from(
            CandidateProfile entity, ExperienceBandResponse band) {
        return new CandidateProfileResponse(
                entity.getId(),
                entity.getUser().getId(),
                entity.getUser().getEmail(),
                entity.getUser().getFullName(),
                entity.getHeadline(),
                entity.getBio(),
                entity.getTargetJobRole() == null ? null : entity.getTargetJobRole().getId(),
                entity.getTargetJobRole() == null ? null : entity.getTargetJobRole().getTitle(),
                entity.getExperienceYears(),
                entity.getExperienceMonths(),
                entity.getTotalExperienceMonths(),
                band,
                entity.getTargetSeniority(),
                entity.getPreferredLanguage(),
                entity.getTargetCompany(),
                entity.getIndustry(),
                entity.getLocation(),
                entity.getPhone(),
                entity.getLinkedinUrl(),
                entity.getGithubUrl(),
                entity.isOnboardingCompleted(),
                entity.getSkills().stream()
                        .map(CandidateSkillResponse::from)
                        .sorted((a, b) -> a.skillName().compareToIgnoreCase(b.skillName()))
                        .toList());
    }
}
