package com.nextroundprep.candidate.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;

/**
 * Full replacement of the candidate's own profile.
 *
 * <p>A PUT rather than a PATCH because the skill list is a set the candidate
 * edits as a whole in the UI; merging partial skill lists would make
 * "I removed a skill" indistinguishable from "I did not mention it".
 */
@Schema(description = "Candidate self-service profile, replaced wholesale")
public record CandidateProfileRequest(
        @Size(max = 200) String headline,
        @Size(max = 2000) String bio,
        UUID targetJobRoleId,
        @Min(0) @Max(60) int experienceYears,
        @Min(0) @Max(11) int experienceMonths,
        @Size(max = 120) String targetSeniority,
        @Size(max = 40) String preferredLanguage,
        @Size(max = 150) String targetCompany,
        @Size(max = 150) String industry,
        @Size(max = 150) String location,
        @Size(max = 40) @Pattern(regexp = "^$|^[0-9+()\\-. ]{6,40}$", message = "must be a phone number")
                String phone,
        @Size(max = 300) @Pattern(regexp = "^$|^https?://.+", message = "must be an http(s) URL")
                String linkedinUrl,
        @Size(max = 300) @Pattern(regexp = "^$|^https?://.+", message = "must be an http(s) URL")
                String githubUrl,
        boolean onboardingCompleted,
        @Valid @Size(max = 200) List<CandidateSkillRequest> skills) {}
