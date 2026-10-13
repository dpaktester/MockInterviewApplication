package com.nextroundprep.catalog.controller;

import com.nextroundprep.catalog.dto.JobRoleResponse;
import com.nextroundprep.catalog.dto.RoleSkillRequirementResponse;
import com.nextroundprep.catalog.dto.SkillResponse;
import com.nextroundprep.catalog.dto.TechnologyResponse;
import com.nextroundprep.catalog.service.CatalogService;
import com.nextroundprep.common.dto.PageResponse;
import com.nextroundprep.common.dto.PageableFactory;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.domain.Sort;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * The top-level read paths the API specification names literally —
 * {@code /api/v1/skills}, {@code /api/v1/technologies} and
 * {@code /api/v1/job-roles}.
 *
 * <p>The full taxonomy, including every write operation, lives under
 * {@code /api/v1/catalog}. These aliases exist because the documented contract
 * promises the short paths for the read endpoints that clients actually use;
 * they delegate to the same service, so the two can never return different
 * data.
 */
@RestController
@Tag(name = "Catalog (short paths)", description = "Specification-level read aliases for the taxonomy")
public class CatalogAliasController {

    private static final Set<String> SKILL_SORTS =
            Set.of("name", "code", "displayOrder", "targetQuestionCount");
    private static final Set<String> ROLE_SORTS = Set.of("title", "code", "displayOrder");
    private static final Set<String> TECHNOLOGY_SORTS = Set.of("name", "code");

    private final CatalogService catalogService;

    public CatalogAliasController(CatalogService catalogService) {
        this.catalogService = catalogService;
    }

    @Operation(summary = "Search skills")
    @GetMapping("/api/v1/skills")
    public PageResponse<SkillResponse> skills(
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

    @Operation(summary = "Fetch one skill, including its aliases")
    @GetMapping("/api/v1/skills/{id}")
    public SkillResponse skill(@PathVariable UUID id) {
        return catalogService.getSkill(id);
    }

    @Operation(summary = "Search technologies")
    @GetMapping("/api/v1/technologies")
    public PageResponse<TechnologyResponse> technologies(
            @RequestParam(required = false) UUID skillId,
            @RequestParam(defaultValue = "true") boolean activeOnly,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size,
            @RequestParam(required = false) String[] sort) {
        return catalogService.searchTechnologies(
                skillId,
                activeOnly,
                search,
                PageableFactory.of(page, size, sort, TECHNOLOGY_SORTS, Sort.by("name")));
    }

    @Operation(summary = "Search job roles")
    @GetMapping("/api/v1/job-roles")
    public PageResponse<JobRoleResponse> jobRoles(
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

    @Operation(summary = "Fetch one job role")
    @GetMapping("/api/v1/job-roles/{id}")
    public JobRoleResponse jobRole(@PathVariable UUID id) {
        return catalogService.getJobRole(id);
    }

    @Operation(summary = "The skills a job role requires")
    @GetMapping("/api/v1/job-roles/{id}/skills")
    public List<RoleSkillRequirementResponse> jobRoleSkills(@PathVariable UUID id) {
        return catalogService.listRequirements(id);
    }
}
