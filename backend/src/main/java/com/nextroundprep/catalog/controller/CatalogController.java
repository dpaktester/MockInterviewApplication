package com.nextroundprep.catalog.controller;

import com.nextroundprep.catalog.dto.ExperienceBandRequest;
import com.nextroundprep.catalog.dto.ExperienceBandResponse;
import com.nextroundprep.catalog.dto.JobFamilyRequest;
import com.nextroundprep.catalog.dto.JobFamilyResponse;
import com.nextroundprep.catalog.dto.JobRoleRequest;
import com.nextroundprep.catalog.dto.JobRoleResponse;
import com.nextroundprep.catalog.dto.RoleSkillRequirementRequest;
import com.nextroundprep.catalog.dto.RoleSkillRequirementResponse;
import com.nextroundprep.catalog.dto.SkillCategoryRequest;
import com.nextroundprep.catalog.dto.SkillCategoryResponse;
import com.nextroundprep.catalog.dto.SkillRequest;
import com.nextroundprep.catalog.dto.SkillResponse;
import com.nextroundprep.catalog.dto.TechnologyRequest;
import com.nextroundprep.catalog.dto.TechnologyResponse;
import com.nextroundprep.catalog.service.CatalogService;
import com.nextroundprep.common.dto.PageResponse;
import com.nextroundprep.common.dto.PageableFactory;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * The configurable taxonomy.
 *
 * <p>Reads are available to any authenticated user because every role needs
 * the pickers. Writes are gated in {@link CatalogService} with {@code
 * @PreAuthorize}, which keeps the rule attached to the operation rather than
 * to a URL prefix.
 */
@RestController
@RequestMapping("/api/v1/catalog")
@Tag(name = "Catalog", description = "Job families, roles, skills, technologies and experience bands")
public class CatalogController {

    private static final Set<String> ROLE_SORTS = Set.of("title", "code", "displayOrder", "createdAt");
    private static final Set<String> SKILL_SORTS = Set.of("name", "code", "displayOrder", "targetQuestionCount");
    private static final Set<String> TECHNOLOGY_SORTS = Set.of("name", "code", "vendor");

    private final CatalogService catalogService;

    public CatalogController(CatalogService catalogService) {
        this.catalogService = catalogService;
    }

    // --- job families -----------------------------------------------------

    @GetMapping("/job-families")
    @Operation(summary = "List job families")
    public List<JobFamilyResponse> listJobFamilies(
            @RequestParam(defaultValue = "true") boolean activeOnly) {
        return catalogService.listJobFamilies(activeOnly);
    }

    @GetMapping("/job-families/{id}")
    @Operation(summary = "Fetch one job family")
    public JobFamilyResponse getJobFamily(@PathVariable UUID id) {
        return catalogService.getJobFamily(id);
    }

    @PostMapping("/job-families")
    @Operation(summary = "Create a job family", description = "Administrators only.")
    public ResponseEntity<JobFamilyResponse> createJobFamily(@Valid @RequestBody JobFamilyRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(catalogService.createJobFamily(request));
    }

    @PutMapping("/job-families/{id}")
    @Operation(summary = "Update a job family", description = "Administrators only.")
    public JobFamilyResponse updateJobFamily(
            @PathVariable UUID id, @Valid @RequestBody JobFamilyRequest request) {
        return catalogService.updateJobFamily(id, request);
    }

    @DeleteMapping("/job-families/{id}")
    @Operation(
            summary = "Retire a job family",
            description =
                    "Administrators only. Deactivates rather than deletes, so existing questions "
                            + "and assessments keep their references.")
    public JobFamilyResponse deactivateJobFamily(@PathVariable UUID id) {
        return catalogService.deactivateJobFamily(id);
    }

    // --- job roles --------------------------------------------------------

    @GetMapping("/job-roles")
    @Operation(summary = "Search job roles")
    public PageResponse<JobRoleResponse> searchJobRoles(
            @RequestParam(required = false) UUID jobFamilyId,
            @RequestParam(defaultValue = "true") boolean activeOnly,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size,
            @RequestParam(required = false) String[] sort) {
        return catalogService.searchJobRoles(
                jobFamilyId,
                activeOnly,
                search,
                PageableFactory.of(page, size, sort, ROLE_SORTS, Sort.by("displayOrder", "title")));
    }

    @GetMapping("/job-roles/{id}")
    @Operation(summary = "Fetch one job role")
    public JobRoleResponse getJobRole(@PathVariable UUID id) {
        return catalogService.getJobRole(id);
    }

    @PostMapping("/job-roles")
    @Operation(summary = "Create a job role", description = "Administrators only.")
    public ResponseEntity<JobRoleResponse> createJobRole(@Valid @RequestBody JobRoleRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(catalogService.createJobRole(request));
    }

    @PutMapping("/job-roles/{id}")
    @Operation(summary = "Update a job role", description = "Administrators only.")
    public JobRoleResponse updateJobRole(@PathVariable UUID id, @Valid @RequestBody JobRoleRequest request) {
        return catalogService.updateJobRole(id, request);
    }

    @DeleteMapping("/job-roles/{id}")
    @Operation(summary = "Retire a job role", description = "Administrators only. Deactivates rather than deletes.")
    public JobRoleResponse deactivateJobRole(@PathVariable UUID id) {
        return catalogService.deactivateJobRole(id);
    }

    // --- role skill requirements -----------------------------------------

    @GetMapping("/job-roles/{id}/skills")
    @Operation(summary = "The skills a job role requires")
    public List<RoleSkillRequirementResponse> listRequirements(@PathVariable UUID id) {
        return catalogService.listRequirements(id);
    }

    @PutMapping("/job-roles/{id}/skills")
    @Operation(
            summary = "Attach or update a required skill",
            description = "Administrators only. Idempotent on (job role, skill).")
    public RoleSkillRequirementResponse upsertRequirement(
            @PathVariable UUID id, @Valid @RequestBody RoleSkillRequirementRequest request) {
        return catalogService.upsertRequirement(id, request);
    }

    @DeleteMapping("/job-roles/{id}/skills/{skillId}")
    @Operation(summary = "Detach a required skill", description = "Administrators only.")
    public ResponseEntity<Void> deleteRequirement(@PathVariable UUID id, @PathVariable UUID skillId) {
        catalogService.deleteRequirement(id, skillId);
        return ResponseEntity.noContent().build();
    }

    // --- skill categories -------------------------------------------------

    @GetMapping("/skill-categories")
    @Operation(summary = "List skill categories")
    public List<SkillCategoryResponse> listSkillCategories(
            @RequestParam(defaultValue = "true") boolean activeOnly) {
        return catalogService.listSkillCategories(activeOnly);
    }

    @PostMapping("/skill-categories")
    @Operation(summary = "Create a skill category", description = "Administrators only.")
    public ResponseEntity<SkillCategoryResponse> createSkillCategory(
            @Valid @RequestBody SkillCategoryRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(catalogService.createSkillCategory(request));
    }

    @PutMapping("/skill-categories/{id}")
    @Operation(summary = "Update a skill category", description = "Administrators only.")
    public SkillCategoryResponse updateSkillCategory(
            @PathVariable UUID id, @Valid @RequestBody SkillCategoryRequest request) {
        return catalogService.updateSkillCategory(id, request);
    }

    @DeleteMapping("/skill-categories/{id}")
    @Operation(summary = "Retire a skill category", description = "Administrators only.")
    public SkillCategoryResponse deactivateSkillCategory(@PathVariable UUID id) {
        return catalogService.deactivateSkillCategory(id);
    }

    // --- skills -----------------------------------------------------------

    @GetMapping("/skills")
    @Operation(summary = "Search skills")
    public PageResponse<SkillResponse> searchSkills(
            @RequestParam(required = false) UUID categoryId,
            @RequestParam(defaultValue = "true") boolean activeOnly,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size,
            @RequestParam(required = false) String[] sort) {
        return catalogService.searchSkills(
                categoryId,
                activeOnly,
                search,
                PageableFactory.of(page, size, sort, SKILL_SORTS, Sort.by("displayOrder", "name")));
    }

    @GetMapping("/skills/{id}")
    @Operation(summary = "Fetch one skill, including its aliases")
    public SkillResponse getSkill(@PathVariable UUID id) {
        return catalogService.getSkill(id);
    }

    @GetMapping("/skills/resolve")
    @Operation(
            summary = "Resolve a free-text token to skills",
            description = "Matches the canonical name, the code, or any registered alias.")
    public List<SkillResponse> resolveSkill(@RequestParam String token) {
        return catalogService.resolveSkillToken(token);
    }

    @PostMapping("/skills")
    @Operation(summary = "Create a skill", description = "Administrators only.")
    public ResponseEntity<SkillResponse> createSkill(@Valid @RequestBody SkillRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(catalogService.createSkill(request));
    }

    @PutMapping("/skills/{id}")
    @Operation(
            summary = "Update a skill",
            description = "Administrators only. A non-null alias list replaces the existing set in full.")
    public SkillResponse updateSkill(@PathVariable UUID id, @Valid @RequestBody SkillRequest request) {
        return catalogService.updateSkill(id, request);
    }

    @DeleteMapping("/skills/{id}")
    @Operation(summary = "Retire a skill", description = "Administrators only. Deactivates rather than deletes.")
    public SkillResponse deactivateSkill(@PathVariable UUID id) {
        return catalogService.deactivateSkill(id);
    }

    // --- technologies -----------------------------------------------------

    @GetMapping("/technologies")
    @Operation(summary = "Search technologies")
    public PageResponse<TechnologyResponse> searchTechnologies(
            @RequestParam(required = false) UUID skillId,
            @RequestParam(defaultValue = "true") boolean activeOnly,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size,
            @RequestParam(required = false) String[] sort) {
        return catalogService.searchTechnologies(
                skillId, activeOnly, search, PageableFactory.of(page, size, sort, TECHNOLOGY_SORTS, Sort.by("name")));
    }

    @PostMapping("/technologies")
    @Operation(summary = "Create a technology", description = "Administrators only.")
    public ResponseEntity<TechnologyResponse> createTechnology(@Valid @RequestBody TechnologyRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(catalogService.createTechnology(request));
    }

    @PutMapping("/technologies/{id}")
    @Operation(summary = "Update a technology", description = "Administrators only.")
    public TechnologyResponse updateTechnology(
            @PathVariable UUID id, @Valid @RequestBody TechnologyRequest request) {
        return catalogService.updateTechnology(id, request);
    }

    @DeleteMapping("/technologies/{id}")
    @Operation(summary = "Retire a technology", description = "Administrators only.")
    public TechnologyResponse deactivateTechnology(@PathVariable UUID id) {
        return catalogService.deactivateTechnology(id);
    }

    // --- experience bands -------------------------------------------------

    @GetMapping("/experience-bands")
    @Operation(
            summary = "List experience bands",
            description = "Each band covers minMonths <= total < maxMonths; a null maxMonths is open-ended.")
    public List<ExperienceBandResponse> listExperienceBands(
            @RequestParam(defaultValue = "true") boolean activeOnly) {
        return catalogService.listExperienceBands(activeOnly);
    }

    @GetMapping("/experience-bands/resolve")
    @Operation(summary = "The band covering a given total experience")
    public ResponseEntity<ExperienceBandResponse> resolveBand(@RequestParam int totalMonths) {
        return catalogService
                .resolveBand(totalMonths)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.noContent().build());
    }

    @PostMapping("/experience-bands")
    @Operation(
            summary = "Create an experience band",
            description = "Administrators only. Rejected if the range overlaps an existing active band.")
    public ResponseEntity<ExperienceBandResponse> createExperienceBand(
            @Valid @RequestBody ExperienceBandRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(catalogService.createExperienceBand(request));
    }

    @PutMapping("/experience-bands/{id}")
    @Operation(summary = "Update an experience band", description = "Administrators only.")
    public ExperienceBandResponse updateExperienceBand(
            @PathVariable UUID id, @Valid @RequestBody ExperienceBandRequest request) {
        return catalogService.updateExperienceBand(id, request);
    }

    @DeleteMapping("/experience-bands/{id}")
    @Operation(summary = "Retire an experience band", description = "Administrators only.")
    public ExperienceBandResponse deactivateExperienceBand(@PathVariable UUID id) {
        return catalogService.deactivateExperienceBand(id);
    }
}
