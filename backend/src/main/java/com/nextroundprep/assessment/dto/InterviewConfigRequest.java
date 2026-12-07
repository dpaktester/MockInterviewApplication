package com.nextroundprep.assessment.dto;

import com.nextroundprep.assessment.entity.DifficultyPreference;
import com.nextroundprep.assessment.entity.SectionType;
import com.nextroundprep.assessment.entity.SessionMode;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;

/**
 * The setup wizard's answers (spec section 7).
 *
 * <p>Only the role, experience, skills, duration and assessment types are
 * required. The resume and job description are optional by specification and
 * are referenced by id — the documents themselves are uploaded separately so
 * a failed parse cannot block interview creation.
 */
public record InterviewConfigRequest(
        @NotNull(message = "A target job role is required") UUID jobRoleId,
        @Min(value = 0, message = "Years of experience cannot be negative")
                @Max(value = 60, message = "Years of experience looks implausible")
                int experienceYears,
        @Min(value = 0, message = "Months of experience cannot be negative")
                @Max(value = 11, message = "Months of experience must be 0-11")
                int experienceMonths,
        @NotEmpty(message = "Select at least one skill to practise")
                @Size(max = 20, message = "Select at most 20 skills")
                List<UUID> skillIds,
        @Min(value = 5, message = "An interview must run for at least 5 minutes")
                @Max(value = 300, message = "An interview may run for at most 300 minutes")
                int durationMinutes,
        @NotEmpty(message = "Select at least one assessment type")
                List<SectionType> sectionTypes,
        DifficultyPreference difficultyPreference,
        SessionMode mode,
        UUID resumeId,
        UUID jobDescriptionId,
        @Size(max = 200) String targetCompany,
        @Size(max = 200) String targetIndustry,
        @Size(max = 60) String preferredLanguage,
        @Size(max = 60) String targetSeniority,
        @Size(max = 25, message = "Focus on at most 25 topics") List<String> focusTopics,
        Long selectionSeed) {

    public int totalExperienceMonths() {
        return experienceYears * 12 + experienceMonths;
    }

    public DifficultyPreference difficultyPreferenceOrDefault() {
        return difficultyPreference == null ? DifficultyPreference.BALANCED : difficultyPreference;
    }

    public SessionMode modeOrDefault() {
        return mode == null ? SessionMode.FULL_INTERVIEW : mode;
    }
}
