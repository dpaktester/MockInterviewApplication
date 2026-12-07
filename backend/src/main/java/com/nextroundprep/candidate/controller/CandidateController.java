package com.nextroundprep.candidate.controller;

import com.nextroundprep.candidate.dto.CandidateProfileRequest;
import com.nextroundprep.candidate.dto.CandidateProfileResponse;
import com.nextroundprep.candidate.dto.CandidateProgressResponse;
import com.nextroundprep.candidate.service.CandidateProfileService;
import com.nextroundprep.security.AppUserPrincipal;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Candidate self-service.
 *
 * <p>Every route is "me": the candidate id is taken from the token and never
 * from the path, so there is no identifier to tamper with.
 */
@RestController
@RequestMapping("/api/v1/candidates")
@Tag(name = "Candidates", description = "Candidate self-service profile and readiness")
public class CandidateController {

    private final CandidateProfileService profileService;

    public CandidateController(CandidateProfileService profileService) {
        this.profileService = profileService;
    }

    @GetMapping("/me")
    @PreAuthorize("hasAnyAuthority('ROLE_CANDIDATE','ROLE_ADMIN')")
    @Operation(
            summary = "Your candidate profile",
            description = "Created empty on first access so a newly registered candidate never sees a 404.")
    public CandidateProfileResponse me(@AuthenticationPrincipal AppUserPrincipal principal) {
        return profileService.getOrCreate(principal.id());
    }

    @PutMapping("/me")
    @PreAuthorize("hasAnyAuthority('ROLE_CANDIDATE','ROLE_ADMIN')")
    @Operation(
            summary = "Replace your candidate profile",
            description =
                    "A full replacement, including the skill list: omitting a skill removes it.")
    public CandidateProfileResponse replaceMe(
            @AuthenticationPrincipal AppUserPrincipal principal,
            @Valid @RequestBody CandidateProfileRequest request) {
        return profileService.replace(principal.id(), request);
    }

    @GetMapping("/me/progress")
    @PreAuthorize("hasAnyAuthority('ROLE_CANDIDATE','ROLE_ADMIN')")
    @Operation(
            summary = "Your readiness",
            description =
                    "Profile completeness plus a gap analysis of the target role's requirements "
                            + "against your declared proficiency.")
    public CandidateProgressResponse progress(@AuthenticationPrincipal AppUserPrincipal principal) {
        return profileService.progress(principal.id());
    }
}
