package com.nextroundprep.candidate.service;

import com.nextroundprep.candidate.dto.CandidateProfileRequest;
import com.nextroundprep.candidate.dto.CandidateProfileResponse;
import com.nextroundprep.candidate.dto.CandidateProgressResponse;
import com.nextroundprep.candidate.dto.CandidateSkillRequest;
import com.nextroundprep.candidate.dto.SkillGapResponse;
import com.nextroundprep.candidate.entity.CandidateProfile;
import com.nextroundprep.candidate.entity.CandidateSkill;
import com.nextroundprep.candidate.repository.CandidateProfileRepository;
import com.nextroundprep.catalog.dto.ExperienceBandResponse;
import com.nextroundprep.catalog.entity.JobRole;
import com.nextroundprep.catalog.entity.ProficiencyLevel;
import com.nextroundprep.catalog.entity.RoleSkillRequirement;
import com.nextroundprep.catalog.entity.Skill;
import com.nextroundprep.catalog.repository.JobRoleRepository;
import com.nextroundprep.catalog.repository.RoleSkillRequirementRepository;
import com.nextroundprep.catalog.service.CatalogService;
import com.nextroundprep.common.exception.NotFoundException;
import com.nextroundprep.common.exception.UnknownReferenceException;
import com.nextroundprep.common.exception.ValidationException;
import com.nextroundprep.user.entity.User;
import com.nextroundprep.user.repository.UserRepository;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Candidate self-service profile and readiness reporting.
 *
 * <p>Scoped deliberately to "me": a candidate can only ever read or write
 * their own profile through this service. Recruiter-facing views of a
 * candidate are a separate, consent-bounded concern and do not reuse these
 * methods.
 */
@Service
public class CandidateProfileService {

    private final CandidateProfileRepository profileRepository;
    private final UserRepository userRepository;
    private final JobRoleRepository jobRoleRepository;
    private final RoleSkillRequirementRepository requirementRepository;
    private final CatalogService catalogService;

    public CandidateProfileService(
            CandidateProfileRepository profileRepository,
            UserRepository userRepository,
            JobRoleRepository jobRoleRepository,
            RoleSkillRequirementRepository requirementRepository,
            CatalogService catalogService) {
        this.profileRepository = profileRepository;
        this.userRepository = userRepository;
        this.jobRoleRepository = jobRoleRepository;
        this.requirementRepository = requirementRepository;
        this.catalogService = catalogService;
    }

    /**
     * The caller's profile, created empty on first read.
     *
     * <p>Auto-creating avoids a 404 on a perfectly normal "I have just
     * registered" state, and means the frontend never has to special-case the
     * difference between "no profile yet" and "empty profile".
     */
    @Transactional
    public CandidateProfileResponse getOrCreate(UUID userId) {
        CandidateProfile profile =
                profileRepository
                        .findByUserIdWithSkills(userId)
                        .orElseGet(() -> profileRepository.save(new CandidateProfile(requireUser(userId))));
        return render(profile);
    }

    /** Replaces the caller's profile wholesale. */
    @Transactional
    public CandidateProfileResponse replace(UUID userId, CandidateProfileRequest request) {
        CandidateProfile profile =
                profileRepository
                        .findByUserIdWithSkills(userId)
                        .orElseGet(() -> new CandidateProfile(requireUser(userId)));

        profile.setHeadline(trimToNull(request.headline()));
        profile.setBio(trimToNull(request.bio()));
        profile.setTargetJobRole(resolveJobRole(request.targetJobRoleId()));
        profile.setExperience(request.experienceYears(), request.experienceMonths());
        profile.setTargetSeniority(trimToNull(request.targetSeniority()));
        profile.setPreferredLanguage(trimToNull(request.preferredLanguage()));
        profile.setTargetCompany(trimToNull(request.targetCompany()));
        profile.setIndustry(trimToNull(request.industry()));
        profile.setLocation(trimToNull(request.location()));
        profile.setPhone(trimToNull(request.phone()));
        profile.setLinkedinUrl(trimToNull(request.linkedinUrl()));
        profile.setGithubUrl(trimToNull(request.githubUrl()));
        profile.setOnboardingCompleted(request.onboardingCompleted());

        applySkills(profile, request.skills());

        return render(profileRepository.save(profile));
    }

    /** Profile completeness and gap analysis against the target role. */
    @Transactional(readOnly = true)
    public CandidateProgressResponse progress(UUID userId) {
        CandidateProfile profile =
                profileRepository
                        .findByUserIdWithSkills(userId)
                        .orElseThrow(() -> NotFoundException.of("Candidate profile"));

        Map<UUID, CandidateSkill> declared =
                profile.getSkills().stream()
                        .collect(Collectors.toMap(skill -> skill.getSkill().getId(), Function.identity()));

        List<SkillGapResponse> gaps = new ArrayList<>();
        int met = 0;
        if (profile.getTargetJobRole() != null) {
            List<RoleSkillRequirement> requirements =
                    requirementRepository.findByJobRole(profile.getTargetJobRole().getId());
            for (RoleSkillRequirement requirement : requirements) {
                // A requirement outside the candidate's experience window is
                // not expected of them yet, so it is neither a gap nor a win.
                if (!requirement.appliesTo(profile.getTotalExperienceMonths())) {
                    continue;
                }
                CandidateSkill claim = declared.get(requirement.getSkill().getId());
                boolean satisfied =
                        claim != null && claim.getProficiency().atLeast(requirement.getMinProficiency());
                if (satisfied) {
                    met++;
                }
                gaps.add(
                        new SkillGapResponse(
                                requirement.getSkill().getId(),
                                requirement.getSkill().getCode(),
                                requirement.getSkill().getName(),
                                requirement.getImportance(),
                                requirement.getMinProficiency(),
                                claim == null ? null : claim.getProficiency(),
                                satisfied));
            }
        }

        int required = gaps.size();
        int readiness = required == 0 ? 0 : Math.round(met * 100f / required);
        long focusCount = profile.getSkills().stream().filter(CandidateSkill::isFocus).count();

        return new CandidateProgressResponse(
                completionPercent(profile),
                profile.isOnboardingCompleted(),
                profile.getTargetJobRole() != null,
                profile.getSkills().size(),
                (int) focusCount,
                required,
                met,
                readiness,
                gaps);
    }

    // --- internals ---------------------------------------------------------

    private void applySkills(CandidateProfile profile, List<CandidateSkillRequest> requested) {
        List<CandidateSkillRequest> rows = requested == null ? List.of() : requested;

        // A skill claimed twice in one payload is a client bug, and silently
        // keeping the last one would hide it.
        Set<UUID> seen = new LinkedHashSet<>();
        for (CandidateSkillRequest row : rows) {
            if (!seen.add(row.skillId())) {
                throw ValidationException.field("skills", "Skill " + row.skillId() + " is listed twice");
            }
        }

        Map<UUID, Skill> skills =
                catalogService.requireSkills(seen).stream()
                        .collect(Collectors.toMap(Skill::getId, Function.identity()));

        // Keep the existing rows that survive, so their ids and timestamps are
        // stable across an edit that only touched one entry.
        Map<UUID, CandidateSkill> existing = new HashMap<>();
        for (CandidateSkill skill : profile.getSkills()) {
            existing.put(skill.getSkill().getId(), skill);
        }
        profile.clearSkills();

        for (CandidateSkillRequest row : rows) {
            CandidateSkill target = existing.get(row.skillId());
            if (target == null) {
                target = new CandidateSkill(profile, skills.get(row.skillId()), row.proficiency());
            }
            target.setProficiency(row.proficiency());
            target.setYearsExperience(
                    row.yearsExperience() == null ? BigDecimal.ZERO : row.yearsExperience());
            target.setSelfRating(row.selfRating());
            target.setFocus(Boolean.TRUE.equals(row.focus()));
            profile.addSkill(target);
        }
    }

    private JobRole resolveJobRole(UUID id) {
        if (id == null) {
            return null;
        }
        return jobRoleRepository
                .findById(id)
                .orElseThrow(() -> new UnknownReferenceException("Job role " + id + " does not exist"));
    }

    private User requireUser(UUID userId) {
        return userRepository.findById(userId).orElseThrow(() -> NotFoundException.of("User"));
    }

    private CandidateProfileResponse render(CandidateProfile profile) {
        Optional<ExperienceBandResponse> band =
                catalogService.resolveBand(profile.getTotalExperienceMonths());
        return CandidateProfileResponse.from(profile, band.orElse(null));
    }

    /**
     * Completeness over the fields a candidate is actually asked to fill in.
     *
     * <p>Only the fields that influence interview generation or that a
     * recruiter would read are counted; counting every nullable column would
     * make the number meaningless.
     */
    private static int completionPercent(CandidateProfile profile) {
        boolean[] filled = {
            profile.getHeadline() != null,
            profile.getBio() != null,
            profile.getTargetJobRole() != null,
            profile.getTotalExperienceMonths() > 0,
            profile.getTargetSeniority() != null,
            profile.getPreferredLanguage() != null,
            profile.getLocation() != null,
            !profile.getSkills().isEmpty()
        };
        int count = 0;
        for (boolean value : filled) {
            if (value) {
                count++;
            }
        }
        return Math.round(count * 100f / filled.length);
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    /** Exposed for the interview builder, which needs the entity, not the DTO. */
    @Transactional(readOnly = true)
    public Optional<CandidateProfile> findByUserId(UUID userId) {
        return profileRepository.findByUserIdWithSkills(userId);
    }

    /** Convenience for selection code that only needs the declared depth per skill. */
    public static Map<UUID, ProficiencyLevel> declaredProficiencies(CandidateProfile profile) {
        return profile.getSkills().stream()
                .collect(
                        Collectors.toMap(
                                skill -> skill.getSkill().getId(), CandidateSkill::getProficiency));
    }
}
