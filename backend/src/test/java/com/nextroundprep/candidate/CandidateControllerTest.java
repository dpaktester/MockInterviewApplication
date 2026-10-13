package com.nextroundprep.candidate;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.nextroundprep.candidate.dto.CandidateProfileRequest;
import com.nextroundprep.candidate.dto.CandidateSkillRequest;
import com.nextroundprep.catalog.entity.JobFamily;
import com.nextroundprep.catalog.entity.JobRole;
import com.nextroundprep.catalog.entity.ProficiencyLevel;
import com.nextroundprep.catalog.entity.RoleSkillRequirement;
import com.nextroundprep.catalog.entity.Skill;
import com.nextroundprep.catalog.entity.SkillCategory;
import com.nextroundprep.catalog.entity.SkillImportance;
import com.nextroundprep.catalog.repository.JobFamilyRepository;
import com.nextroundprep.catalog.repository.JobRoleRepository;
import com.nextroundprep.catalog.repository.RoleSkillRequirementRepository;
import com.nextroundprep.catalog.repository.SkillCategoryRepository;
import com.nextroundprep.catalog.repository.SkillRepository;
import com.nextroundprep.support.AbstractWebTest;
import com.nextroundprep.user.entity.RoleCode;
import com.nextroundprep.user.entity.User;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;

@DisplayName("Candidate self-service profile")
class CandidateControllerTest extends AbstractWebTest {

    @Autowired private JobFamilyRepository jobFamilyRepository;
    @Autowired private JobRoleRepository jobRoleRepository;
    @Autowired private SkillCategoryRepository skillCategoryRepository;
    @Autowired private SkillRepository skillRepository;
    @Autowired private RoleSkillRequirementRepository requirementRepository;

    private User candidate;
    private JobRole targetRole;
    private Skill java;
    private Skill sql;

    @BeforeEach
    void setUpCatalog() {
        candidate = createUser("candidate@example.com", RoleCode.ROLE_CANDIDATE);

        JobFamily family = jobFamilyRepository.save(new JobFamily("ENGINEERING", "Engineering"));
        targetRole = jobRoleRepository.save(new JobRole(family, "BACKEND_ENGINEER", "Backend Engineer"));

        SkillCategory category =
                skillCategoryRepository.save(new SkillCategory("LANGUAGES", "Programming Languages"));
        java = skillRepository.save(new Skill(category, "JAVA", "Java"));
        sql = skillRepository.save(new Skill(category, "SQL", "SQL"));
    }

    private CandidateProfileRequest profile(
            UUID roleId, int years, int months, List<CandidateSkillRequest> skills) {
        return new CandidateProfileRequest(
                "Backend engineer",
                "Ten years of JVM work.",
                roleId,
                years,
                months,
                "Consultant",
                "java",
                "Acme",
                "Finance",
                "Pune",
                null,
                null,
                null,
                true,
                skills);
    }

    @Test
    @DisplayName("a first read creates an empty profile instead of returning 404")
    void firstReadCreatesTheProfile() throws Exception {
        mockMvc.perform(get("/api/v1/candidates/me").with(as(candidate)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value(candidate.getId().toString()))
                .andExpect(jsonPath("$.totalExperienceMonths").value(0))
                .andExpect(jsonPath("$.onboardingCompleted").value(false))
                .andExpect(jsonPath("$.skills").isEmpty());
    }

    @Test
    @DisplayName("the endpoint requires authentication")
    void anonymousIsRejected() throws Exception {
        mockMvc.perform(get("/api/v1/candidates/me")).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("a recruiter has no candidate profile of their own")
    void recruiterIsForbidden() throws Exception {
        User recruiter = createUser("recruiter@example.com", RoleCode.ROLE_RECRUITER);
        mockMvc.perform(get("/api/v1/candidates/me").with(as(recruiter)))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("exact years and months are flattened to a month total")
    void experienceIsFlattenedToMonths() throws Exception {
        mockMvc.perform(
                        put("/api/v1/candidates/me")
                                .with(as(candidate))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(json(profile(targetRole.getId(), 7, 5, List.of()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.experienceYears").value(7))
                .andExpect(jsonPath("$.experienceMonths").value(5))
                .andExpect(jsonPath("$.totalExperienceMonths").value(89));
    }

    @Test
    @DisplayName("months outside 0-11 are rejected rather than silently carried")
    void monthsAreBounded() throws Exception {
        mockMvc.perform(
                        put("/api/v1/candidates/me")
                                .with(as(candidate))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(json(profile(null, 3, 14, List.of()))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_FAILED"));
    }

    @Test
    @DisplayName("a PUT replaces the skill list, so an omitted skill is removed")
    void skillListIsReplacedWholesale() throws Exception {
        mockMvc.perform(
                        put("/api/v1/candidates/me")
                                .with(as(candidate))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        json(
                                                profile(
                                                        targetRole.getId(),
                                                        5,
                                                        0,
                                                        List.of(
                                                                new CandidateSkillRequest(
                                                                        java.getId(),
                                                                        ProficiencyLevel.ADVANCED,
                                                                        new BigDecimal("5.0"),
                                                                        4,
                                                                        true),
                                                                new CandidateSkillRequest(
                                                                        sql.getId(),
                                                                        ProficiencyLevel.BEGINNER,
                                                                        BigDecimal.ONE,
                                                                        null,
                                                                        false))))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.skills.length()").value(2));

        mockMvc.perform(
                        put("/api/v1/candidates/me")
                                .with(as(candidate))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        json(
                                                profile(
                                                        targetRole.getId(),
                                                        5,
                                                        0,
                                                        List.of(
                                                                new CandidateSkillRequest(
                                                                        java.getId(),
                                                                        ProficiencyLevel.EXPERT,
                                                                        new BigDecimal("6.0"),
                                                                        5,
                                                                        true))))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.skills.length()").value(1))
                .andExpect(jsonPath("$.skills[0].skillCode").value("JAVA"))
                .andExpect(jsonPath("$.skills[0].proficiency").value("EXPERT"));
    }

    @Test
    @DisplayName("the same skill listed twice is a client error, not a silent overwrite")
    void duplicateSkillIsRejected() throws Exception {
        CandidateSkillRequest row =
                new CandidateSkillRequest(java.getId(), ProficiencyLevel.ADVANCED, BigDecimal.ONE, 3, false);

        mockMvc.perform(
                        put("/api/v1/candidates/me")
                                .with(as(candidate))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(json(profile(null, 2, 0, List.of(row, row)))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_FAILED"));
    }

    @Test
    @DisplayName("an unknown skill id is an unknown reference")
    void unknownSkillIsRejected() throws Exception {
        mockMvc.perform(
                        put("/api/v1/candidates/me")
                                .with(as(candidate))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        json(
                                                profile(
                                                        null,
                                                        2,
                                                        0,
                                                        List.of(
                                                                new CandidateSkillRequest(
                                                                        UUID.randomUUID(),
                                                                        ProficiencyLevel.BEGINNER,
                                                                        BigDecimal.ZERO,
                                                                        null,
                                                                        false))))))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.error").value("UNKNOWN_REFERENCE"));
    }

    @Test
    @DisplayName("an unknown target role is an unknown reference")
    void unknownJobRoleIsRejected() throws Exception {
        mockMvc.perform(
                        put("/api/v1/candidates/me")
                                .with(as(candidate))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(json(profile(UUID.randomUUID(), 2, 0, List.of()))))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.error").value("UNKNOWN_REFERENCE"));
    }

    @Test
    @DisplayName("progress measures declared proficiency against the target role's requirements")
    void progressReportsTheSkillGap() throws Exception {
        RoleSkillRequirement javaRequirement = new RoleSkillRequirement(targetRole, java);
        javaRequirement.setMinProficiency(ProficiencyLevel.ADVANCED);
        javaRequirement.setImportance(SkillImportance.CORE);
        RoleSkillRequirement sqlRequirement = new RoleSkillRequirement(targetRole, sql);
        sqlRequirement.setMinProficiency(ProficiencyLevel.INTERMEDIATE);
        sqlRequirement.setImportance(SkillImportance.CORE);
        requirementRepository.saveAll(List.of(javaRequirement, sqlRequirement));

        mockMvc.perform(
                        put("/api/v1/candidates/me")
                                .with(as(candidate))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        json(
                                                profile(
                                                        targetRole.getId(),
                                                        6,
                                                        0,
                                                        List.of(
                                                                new CandidateSkillRequest(
                                                                        java.getId(),
                                                                        ProficiencyLevel.EXPERT,
                                                                        new BigDecimal("6.0"),
                                                                        5,
                                                                        true))))))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/candidates/me/progress").with(as(candidate)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.requiredSkillCount").value(2))
                .andExpect(jsonPath("$.requirementsMet").value(1))
                .andExpect(jsonPath("$.readinessPercent").value(50))
                .andExpect(jsonPath("$.declaredSkillCount").value(1))
                .andExpect(jsonPath("$.focusSkillCount").value(1))
                .andExpect(jsonPath("$.gaps[?(@.skillCode=='SQL')].met").value(false));
    }

    @Test
    @DisplayName("a requirement outside the candidate's experience window is not counted as a gap")
    void requirementsOutsideTheWindowAreIgnored() throws Exception {
        RoleSkillRequirement seniorOnly = new RoleSkillRequirement(targetRole, sql);
        seniorOnly.setMinProficiency(ProficiencyLevel.EXPERT);
        seniorOnly.setMinExperienceMonths(120);
        requirementRepository.save(seniorOnly);

        mockMvc.perform(
                        put("/api/v1/candidates/me")
                                .with(as(candidate))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(json(profile(targetRole.getId(), 2, 0, List.of()))))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/candidates/me/progress").with(as(candidate)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.requiredSkillCount").value(0))
                .andExpect(jsonPath("$.readinessPercent").value(0));
    }

    @Test
    @DisplayName("one candidate cannot see another's profile")
    void profilesAreIsolated() throws Exception {
        User other = createUser("other@example.com", RoleCode.ROLE_CANDIDATE);

        mockMvc.perform(
                        put("/api/v1/candidates/me")
                                .with(as(candidate))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(json(profile(targetRole.getId(), 9, 0, List.of()))))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/candidates/me").with(as(other)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value(other.getId().toString()))
                .andExpect(jsonPath("$.totalExperienceMonths").value(0));
    }
}
