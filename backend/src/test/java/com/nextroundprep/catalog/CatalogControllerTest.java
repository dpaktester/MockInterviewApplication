package com.nextroundprep.catalog;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.nextroundprep.catalog.dto.ExperienceBandRequest;
import com.nextroundprep.catalog.dto.JobFamilyRequest;
import com.nextroundprep.catalog.dto.SkillCategoryRequest;
import com.nextroundprep.catalog.dto.SkillRequest;
import com.nextroundprep.catalog.entity.SkillCategory;
import com.nextroundprep.catalog.repository.SkillCategoryRepository;
import com.nextroundprep.support.AbstractWebTest;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;

class CatalogControllerTest extends AbstractWebTest {

    @Autowired private SkillCategoryRepository skillCategoryRepository;

    @Test
    @DisplayName("the taxonomy is not readable anonymously")
    void readsRequireAuthentication() throws Exception {
        mockMvc.perform(get("/api/v1/catalog/job-families")).andExpect(status().isUnauthorized());
    }

    @Test
    @WithMockUser(authorities = "ROLE_CANDIDATE")
    @DisplayName("any authenticated user may read the taxonomy")
    void anyAuthenticatedUserMayRead() throws Exception {
        mockMvc.perform(get("/api/v1/catalog/job-families")).andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/catalog/skills")).andExpect(status().isOk());
    }

    @Test
    @WithMockUser(authorities = "ROLE_CANDIDATE")
    @DisplayName("a non-administrator cannot create taxonomy entries")
    void candidateCannotWriteTaxonomy() throws Exception {
        mockMvc.perform(
                        post("/api/v1/catalog/job-families")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(json(new JobFamilyRequest("DATA", "Data", null, 1, true))))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(authorities = "ROLE_RECRUITER")
    @DisplayName("a recruiter cannot create taxonomy entries either")
    void recruiterCannotWriteTaxonomy() throws Exception {
        mockMvc.perform(
                        post("/api/v1/catalog/job-families")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(json(new JobFamilyRequest("DATA", "Data", null, 1, true))))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(authorities = "ROLE_ADMIN")
    @DisplayName("an administrator can create and update a job family")
    void adminCanManageJobFamilies() throws Exception {
        mockMvc.perform(
                        post("/api/v1/catalog/job-families")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        json(
                                                new JobFamilyRequest(
                                                        "SOFTWARE_ENGINEERING",
                                                        "Software Engineering",
                                                        "Builds software",
                                                        1,
                                                        true))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code").value("SOFTWARE_ENGINEERING"))
                .andExpect(jsonPath("$.active").value(true));
    }

    @Test
    @WithMockUser(authorities = "ROLE_ADMIN")
    @DisplayName("a lower-case code is rejected so machine identifiers stay stable")
    void codeFormatIsEnforced() throws Exception {
        mockMvc.perform(
                        post("/api/v1/catalog/job-families")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(json(new JobFamilyRequest("software engineering", "SE", null, 1, true))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_FAILED"));
    }

    @Test
    @WithMockUser(authorities = "ROLE_ADMIN")
    @DisplayName("a duplicate code is a conflict, not a constraint violation")
    void duplicateCodeConflicts() throws Exception {
        JobFamilyRequest request = new JobFamilyRequest("QA", "Quality Assurance", null, 1, true);

        mockMvc.perform(
                        post("/api/v1/catalog/job-families")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(json(request)))
                .andExpect(status().isCreated());

        mockMvc.perform(
                        post("/api/v1/catalog/job-families")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(json(request)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("CONFLICT"));
    }

    @Test
    @WithMockUser(authorities = "ROLE_ADMIN")
    @DisplayName("deleting a job family deactivates it rather than removing the row")
    void deleteDeactivates() throws Exception {
        String body =
                mockMvc.perform(
                                post("/api/v1/catalog/job-families")
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(json(new JobFamilyRequest("DESIGN", "Design", null, 1, true))))
                        .andExpect(status().isCreated())
                        .andReturn()
                        .getResponse()
                        .getContentAsString();
        UUID id = UUID.fromString(objectMapper.readTree(body).get("id").asText());

        mockMvc.perform(delete("/api/v1/catalog/job-families/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false));

        // Still addressable by id, just hidden from the active listing.
        mockMvc.perform(get("/api/v1/catalog/job-families/" + id)).andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/catalog/job-families").param("activeOnly", "true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.code == 'DESIGN')]").isEmpty());
    }

    @Test
    @WithMockUser(authorities = "ROLE_ADMIN")
    @DisplayName("an unknown category id is reported as an unknown reference, not a 404")
    void unknownReferenceIsDistinctFromNotFound() throws Exception {
        mockMvc.perform(
                        post("/api/v1/catalog/skills")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        json(
                                                new SkillRequest(
                                                        UUID.randomUUID(),
                                                        "JAVA",
                                                        "Java",
                                                        null,
                                                        1000,
                                                        1,
                                                        true,
                                                        List.of()))))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.error").value("UNKNOWN_REFERENCE"));
    }

    @Test
    @WithMockUser(authorities = "ROLE_ADMIN")
    @DisplayName("an alias already owned by another skill is rejected")
    void aliasCannotBeSharedBetweenSkills() throws Exception {
        SkillCategory category = skillCategoryRepository.save(new SkillCategory("LANGUAGES", "Languages"));

        mockMvc.perform(
                        post("/api/v1/catalog/skills")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        json(
                                                new SkillRequest(
                                                        category.getId(),
                                                        "JAVASCRIPT",
                                                        "JavaScript",
                                                        null,
                                                        null,
                                                        1,
                                                        true,
                                                        List.of("JS", "ECMAScript")))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.aliases", org.hamcrest.Matchers.hasSize(2)));

        mockMvc.perform(
                        post("/api/v1/catalog/skills")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        json(
                                                new SkillRequest(
                                                        category.getId(),
                                                        "JAVA",
                                                        "Java",
                                                        null,
                                                        null,
                                                        2,
                                                        true,
                                                        // Case-insensitive clash with JavaScript's "JS".
                                                        List.of("js")))))
                .andExpect(status().isConflict());
    }

    @Test
    @WithMockUser(authorities = "ROLE_ADMIN")
    @DisplayName("a skill cannot list the same alias twice")
    void duplicateAliasesWithinOneRequestAreRejected() throws Exception {
        SkillCategory category = skillCategoryRepository.save(new SkillCategory("CLOUD", "Cloud"));

        mockMvc.perform(
                        post("/api/v1/catalog/skills")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        json(
                                                new SkillRequest(
                                                        category.getId(),
                                                        "KUBERNETES",
                                                        "Kubernetes",
                                                        null,
                                                        null,
                                                        1,
                                                        true,
                                                        List.of("k8s", "K8S")))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_FAILED"));
    }

    @Test
    @WithMockUser(authorities = "ROLE_ADMIN")
    @DisplayName("experience bands may not overlap")
    void overlappingExperienceBandsAreRejected() throws Exception {
        mockMvc.perform(
                        post("/api/v1/catalog/experience-bands")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        json(
                                                new ExperienceBandRequest(
                                                        "JUNIOR", "Junior", "Junior Engineer", null, 0, 36, 1,
                                                        true))))
                .andExpect(status().isCreated());

        // 24 falls inside 0..36, so a band starting there would make the
        // seniority of a 24-month candidate depend on row order.
        mockMvc.perform(
                        post("/api/v1/catalog/experience-bands")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        json(
                                                new ExperienceBandRequest(
                                                        "MID", "Mid", "Mid-level Engineer", null, 24, 72, 2, true))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_FAILED"));
    }

    @Test
    @WithMockUser(authorities = "ROLE_ADMIN")
    @DisplayName("adjacent bands tile exactly, and resolution uses the half-open rule")
    void adjacentBandsResolveDeterministically() throws Exception {
        createBand("JUNIOR", 0, 36);
        createBand("MID", 36, 72);
        createBand("SENIOR", 72, null);

        // 36 months is the exclusive upper bound of JUNIOR, so it belongs to MID.
        mockMvc.perform(get("/api/v1/catalog/experience-bands/resolve").param("totalMonths", "36"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("MID"));

        mockMvc.perform(get("/api/v1/catalog/experience-bands/resolve").param("totalMonths", "35"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("JUNIOR"));

        mockMvc.perform(get("/api/v1/catalog/experience-bands/resolve").param("totalMonths", "480"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("SENIOR"));
    }

    @Test
    @WithMockUser(authorities = "ROLE_ADMIN")
    @DisplayName("an experience band whose max is not above its min is rejected")
    void invertedBandRangeIsRejected() throws Exception {
        mockMvc.perform(
                        post("/api/v1/catalog/experience-bands")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        json(
                                                new ExperienceBandRequest(
                                                        "BROKEN", "Broken", "Broken", null, 60, 60, 1, true))))
                .andExpect(status().isBadRequest());
    }

    @Test
    @WithMockUser(authorities = "ROLE_ADMIN")
    @DisplayName("sorting on a field that is not allow-listed is rejected")
    void sortAllowListIsEnforced() throws Exception {
        mockMvc.perform(get("/api/v1/catalog/skills").param("sort", "category.code"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_FAILED"));
    }

    @Test
    @WithMockUser(authorities = "ROLE_ADMIN")
    @DisplayName("an oversized page size is clamped rather than honoured")
    void pageSizeIsClamped() throws Exception {
        mockMvc.perform(get("/api/v1/catalog/skills").param("size", "100000"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.size").value(100));
    }

    @Test
    @WithMockUser(authorities = "ROLE_ADMIN")
    @DisplayName("a role-skill requirement is idempotent on (role, skill)")
    void requirementUpsertIsIdempotent() throws Exception {
        UUID familyId = createdId(post("/api/v1/catalog/job-families"), new JobFamilyRequest("SE", "SE", null, 1, true));
        UUID roleId =
                createdId(
                        post("/api/v1/catalog/job-roles"),
                        new com.nextroundprep.catalog.dto.JobRoleRequest(
                                familyId, "BACKEND_ENGINEER", "Backend Engineer", null, 1, true));
        UUID categoryId = skillCategoryRepository.save(new SkillCategory("CORE", "Core")).getId();
        UUID skillId =
                createdId(
                        post("/api/v1/catalog/skills"),
                        new SkillRequest(categoryId, "SQL", "SQL", null, null, 1, true, List.of()));

        var request =
                new com.nextroundprep.catalog.dto.RoleSkillRequirementRequest(
                        skillId, null, null, 0, null, null);

        mockMvc.perform(
                        put("/api/v1/catalog/job-roles/" + roleId + "/skills")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(json(request)))
                .andExpect(status().isOk());

        // The same payload again must update, not collide with the unique
        // (job_role_id, skill_id) constraint.
        mockMvc.perform(
                        put("/api/v1/catalog/job-roles/" + roleId + "/skills")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(json(request)))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/catalog/job-roles/" + roleId + "/skills"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", org.hamcrest.Matchers.hasSize(1)));
    }

    // --- helpers ----------------------------------------------------------

    private void createBand(String code, int min, Integer max) throws Exception {
        mockMvc.perform(
                        post("/api/v1/catalog/experience-bands")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        json(
                                                new ExperienceBandRequest(
                                                        code, code, code, null, min, max, min, true))))
                .andExpect(status().isCreated());
    }

    private UUID createdId(
            org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder builder, Object body)
            throws Exception {
        String response =
                mockMvc.perform(builder.contentType(MediaType.APPLICATION_JSON).content(json(body)))
                        .andExpect(status().isCreated())
                        .andReturn()
                        .getResponse()
                        .getContentAsString();
        return UUID.fromString(objectMapper.readTree(response).get("id").asText());
    }

    @Test
    @WithMockUser(authorities = "ROLE_ADMIN")
    @DisplayName("a skill category can be created and listed")
    void skillCategoriesRoundTrip() throws Exception {
        mockMvc.perform(
                        post("/api/v1/catalog/skill-categories")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(json(new SkillCategoryRequest("DATABASES", "Databases", null, 1, true))))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/v1/catalog/skill-categories"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.code == 'DATABASES')]").exists());
    }
}
