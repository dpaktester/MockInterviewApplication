package com.nextroundprep.catalog.service;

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
import com.nextroundprep.catalog.entity.ExperienceBand;
import com.nextroundprep.catalog.entity.JobFamily;
import com.nextroundprep.catalog.entity.JobRole;
import com.nextroundprep.catalog.entity.ProficiencyLevel;
import com.nextroundprep.catalog.entity.RoleSkillRequirement;
import com.nextroundprep.catalog.entity.Skill;
import com.nextroundprep.catalog.entity.SkillAlias;
import com.nextroundprep.catalog.entity.SkillCategory;
import com.nextroundprep.catalog.entity.SkillImportance;
import com.nextroundprep.catalog.entity.Technology;
import com.nextroundprep.catalog.repository.ExperienceBandRepository;
import com.nextroundprep.catalog.repository.JobFamilyRepository;
import com.nextroundprep.catalog.repository.JobRoleRepository;
import com.nextroundprep.catalog.repository.RoleSkillRequirementRepository;
import com.nextroundprep.catalog.repository.SkillAliasRepository;
import com.nextroundprep.catalog.repository.SkillCategoryRepository;
import com.nextroundprep.catalog.repository.SkillRepository;
import com.nextroundprep.catalog.repository.TechnologyRepository;
import com.nextroundprep.common.dto.PageResponse;
import com.nextroundprep.common.exception.ConflictException;
import com.nextroundprep.common.exception.NotFoundException;
import com.nextroundprep.common.exception.UnknownReferenceException;
import com.nextroundprep.common.exception.ValidationException;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * CRUD over the configurable taxonomy: job families, job roles, skill
 * categories, skills, technologies, role-skill requirements and experience
 * bands.
 *
 * <p>One service rather than seven because these types share a single
 * lifecycle — they are reference data edited together in the admin taxonomy
 * screen, and their only interesting behaviour is the referential and
 * uniqueness checking that has to look across them.
 *
 * <p><b>Reads are open to any authenticated user</b> (every picker in the
 * product needs them) <b>and writes are administrator-only.</b> Mutating
 * methods carry {@code @PreAuthorize} individually instead of relying on a URL
 * pattern, so the rule holds even if a future controller exposes them
 * elsewhere.
 */
@Service
public class CatalogService {

    private final JobFamilyRepository jobFamilyRepository;
    private final JobRoleRepository jobRoleRepository;
    private final SkillCategoryRepository skillCategoryRepository;
    private final SkillRepository skillRepository;
    private final SkillAliasRepository skillAliasRepository;
    private final TechnologyRepository technologyRepository;
    private final RoleSkillRequirementRepository requirementRepository;
    private final ExperienceBandRepository experienceBandRepository;

    public CatalogService(
            JobFamilyRepository jobFamilyRepository,
            JobRoleRepository jobRoleRepository,
            SkillCategoryRepository skillCategoryRepository,
            SkillRepository skillRepository,
            SkillAliasRepository skillAliasRepository,
            TechnologyRepository technologyRepository,
            RoleSkillRequirementRepository requirementRepository,
            ExperienceBandRepository experienceBandRepository) {
        this.jobFamilyRepository = jobFamilyRepository;
        this.jobRoleRepository = jobRoleRepository;
        this.skillCategoryRepository = skillCategoryRepository;
        this.skillRepository = skillRepository;
        this.skillAliasRepository = skillAliasRepository;
        this.technologyRepository = technologyRepository;
        this.requirementRepository = requirementRepository;
        this.experienceBandRepository = experienceBandRepository;
    }

    // ======================================================================
    // Job families
    // ======================================================================

    @Transactional(readOnly = true)
    public List<JobFamilyResponse> listJobFamilies(boolean activeOnly) {
        return jobFamilyRepository.findAllOrdered(activeOnly).stream().map(JobFamilyResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public JobFamilyResponse getJobFamily(UUID id) {
        return JobFamilyResponse.from(requireJobFamily(id));
    }

    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    @Transactional
    public JobFamilyResponse createJobFamily(JobFamilyRequest request) {
        if (jobFamilyRepository.existsByCode(request.code())) {
            throw new ConflictException("A job family with code '" + request.code() + "' already exists");
        }
        JobFamily family = new JobFamily(request.code(), request.name().trim());
        family.setDescription(trimToNull(request.description()));
        family.setDisplayOrder(orDefault(request.displayOrder(), 0));
        family.setActive(orDefault(request.active(), true));
        return JobFamilyResponse.from(jobFamilyRepository.save(family));
    }

    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    @Transactional
    public JobFamilyResponse updateJobFamily(UUID id, JobFamilyRequest request) {
        JobFamily family = requireJobFamily(id);
        if (jobFamilyRepository.existsByCodeAndIdNot(request.code(), id)) {
            throw new ConflictException("A job family with code '" + request.code() + "' already exists");
        }
        family.setCode(request.code());
        family.setName(request.name().trim());
        family.setDescription(trimToNull(request.description()));
        family.setDisplayOrder(orDefault(request.displayOrder(), family.getDisplayOrder()));
        family.setActive(orDefault(request.active(), family.isActive()));
        return JobFamilyResponse.from(jobFamilyRepository.save(family));
    }

    /**
     * Retires a job family.
     *
     * <p>Deactivation, not deletion: questions, assessments and reports point
     * at roles in this family, and the schema's {@code ON DELETE RESTRICT}
     * would reject the delete anyway. Hiding it from pickers is what the
     * administrator actually wants.
     */
    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    @Transactional
    public JobFamilyResponse deactivateJobFamily(UUID id) {
        JobFamily family = requireJobFamily(id);
        family.setActive(false);
        return JobFamilyResponse.from(jobFamilyRepository.save(family));
    }

    // ======================================================================
    // Job roles
    // ======================================================================

    @Transactional(readOnly = true)
    public PageResponse<JobRoleResponse> searchJobRoles(
            UUID familyId, boolean activeOnly, String search, Pageable pageable) {
        String query = trimToNull(search);
        return PageResponse.from(
                query == null
                        ? jobRoleRepository.search(familyId, activeOnly, pageable)
                        : jobRoleRepository.searchByText(familyId, activeOnly, query, pageable),
                JobRoleResponse::from);
    }

    @Transactional(readOnly = true)
    public JobRoleResponse getJobRole(UUID id) {
        return JobRoleResponse.from(requireJobRole(id));
    }

    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    @Transactional
    public JobRoleResponse createJobRole(JobRoleRequest request) {
        if (jobRoleRepository.existsByCode(request.code())) {
            throw new ConflictException("A job role with code '" + request.code() + "' already exists");
        }
        JobRole role = new JobRole(requireJobFamily(request.jobFamilyId()), request.code(), request.title().trim());
        role.setDescription(trimToNull(request.description()));
        role.setDisplayOrder(orDefault(request.displayOrder(), 0));
        role.setActive(orDefault(request.active(), true));
        return JobRoleResponse.from(jobRoleRepository.save(role));
    }

    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    @Transactional
    public JobRoleResponse updateJobRole(UUID id, JobRoleRequest request) {
        JobRole role = requireJobRole(id);
        if (jobRoleRepository.existsByCodeAndIdNot(request.code(), id)) {
            throw new ConflictException("A job role with code '" + request.code() + "' already exists");
        }
        role.setJobFamily(requireJobFamily(request.jobFamilyId()));
        role.setCode(request.code());
        role.setTitle(request.title().trim());
        role.setDescription(trimToNull(request.description()));
        role.setDisplayOrder(orDefault(request.displayOrder(), role.getDisplayOrder()));
        role.setActive(orDefault(request.active(), role.isActive()));
        return JobRoleResponse.from(jobRoleRepository.save(role));
    }

    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    @Transactional
    public JobRoleResponse deactivateJobRole(UUID id) {
        JobRole role = requireJobRole(id);
        role.setActive(false);
        return JobRoleResponse.from(jobRoleRepository.save(role));
    }

    // ======================================================================
    // Skill categories
    // ======================================================================

    @Transactional(readOnly = true)
    public List<SkillCategoryResponse> listSkillCategories(boolean activeOnly) {
        return skillCategoryRepository.findAllOrdered(activeOnly).stream()
                .map(SkillCategoryResponse::from)
                .toList();
    }

    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    @Transactional
    public SkillCategoryResponse createSkillCategory(SkillCategoryRequest request) {
        if (skillCategoryRepository.existsByCode(request.code())) {
            throw new ConflictException("A skill category with code '" + request.code() + "' already exists");
        }
        SkillCategory category = new SkillCategory(request.code(), request.name().trim());
        category.setDescription(trimToNull(request.description()));
        category.setDisplayOrder(orDefault(request.displayOrder(), 0));
        category.setActive(orDefault(request.active(), true));
        return SkillCategoryResponse.from(skillCategoryRepository.save(category));
    }

    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    @Transactional
    public SkillCategoryResponse updateSkillCategory(UUID id, SkillCategoryRequest request) {
        SkillCategory category = requireSkillCategory(id);
        if (skillCategoryRepository.existsByCodeAndIdNot(request.code(), id)) {
            throw new ConflictException("A skill category with code '" + request.code() + "' already exists");
        }
        category.setCode(request.code());
        category.setName(request.name().trim());
        category.setDescription(trimToNull(request.description()));
        category.setDisplayOrder(orDefault(request.displayOrder(), category.getDisplayOrder()));
        category.setActive(orDefault(request.active(), category.isActive()));
        return SkillCategoryResponse.from(skillCategoryRepository.save(category));
    }

    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    @Transactional
    public SkillCategoryResponse deactivateSkillCategory(UUID id) {
        SkillCategory category = requireSkillCategory(id);
        category.setActive(false);
        return SkillCategoryResponse.from(skillCategoryRepository.save(category));
    }

    // ======================================================================
    // Skills
    // ======================================================================

    @Transactional(readOnly = true)
    public PageResponse<SkillResponse> searchSkills(
            UUID categoryId, boolean activeOnly, String search, Pageable pageable) {
        return PageResponse.from(
                skillRepository.search(categoryId, activeOnly, trimToNull(search), pageable), SkillResponse::from);
    }

    @Transactional(readOnly = true)
    public SkillResponse getSkill(UUID id) {
        return SkillResponse.withAliases(
                skillRepository.findByIdWithDetails(id).orElseThrow(() -> NotFoundException.of("Skill")));
    }

    /** Resolves a free-text token to skills, used by résumé and JD matching. */
    @Transactional(readOnly = true)
    public List<SkillResponse> resolveSkillToken(String token) {
        if (token == null || token.isBlank()) {
            return List.of();
        }
        return skillRepository.findByNameOrAlias(token.trim()).stream().map(SkillResponse::from).toList();
    }

    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    @Transactional
    public SkillResponse createSkill(SkillRequest request) {
        if (skillRepository.existsByCode(request.code())) {
            throw new ConflictException("A skill with code '" + request.code() + "' already exists");
        }
        Skill skill = new Skill(requireSkillCategory(request.categoryId()), request.code(), request.name().trim());
        skill.setDescription(trimToNull(request.description()));
        skill.setTargetQuestionCount(orDefault(request.targetQuestionCount(), 1000));
        skill.setDisplayOrder(orDefault(request.displayOrder(), 0));
        skill.setActive(orDefault(request.active(), true));
        applyAliases(skill, request.aliases());
        return SkillResponse.withAliases(skillRepository.save(skill));
    }

    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    @Transactional
    public SkillResponse updateSkill(UUID id, SkillRequest request) {
        Skill skill = skillRepository.findByIdWithDetails(id).orElseThrow(() -> NotFoundException.of("Skill"));
        if (skillRepository.existsByCodeAndIdNot(request.code(), id)) {
            throw new ConflictException("A skill with code '" + request.code() + "' already exists");
        }
        skill.setCategory(requireSkillCategory(request.categoryId()));
        skill.setCode(request.code());
        skill.setName(request.name().trim());
        skill.setDescription(trimToNull(request.description()));
        skill.setTargetQuestionCount(orDefault(request.targetQuestionCount(), skill.getTargetQuestionCount()));
        skill.setDisplayOrder(orDefault(request.displayOrder(), skill.getDisplayOrder()));
        skill.setActive(orDefault(request.active(), skill.isActive()));
        if (request.aliases() != null) {
            skill.clearAliases();
            applyAliases(skill, request.aliases());
        }
        return SkillResponse.withAliases(skillRepository.save(skill));
    }

    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    @Transactional
    public SkillResponse deactivateSkill(UUID id) {
        Skill skill = skillRepository.findByIdWithDetails(id).orElseThrow(() -> NotFoundException.of("Skill"));
        skill.setActive(false);
        return SkillResponse.withAliases(skillRepository.save(skill));
    }

    /**
     * Replaces a skill's alias set, rejecting any alias already owned by a
     * different skill.
     *
     * <p>Checked in the application as well as by {@code
     * uq_skill_aliases_alias_lower} so the caller gets a message naming the
     * conflicting skill rather than an opaque constraint violation — and
     * because the duplicate may be within the submitted list itself, which no
     * database constraint can catch before the flush.
     */
    private void applyAliases(Skill skill, List<String> aliases) {
        if (aliases == null || aliases.isEmpty()) {
            return;
        }
        Set<String> seen = new LinkedHashSet<>();
        for (String raw : aliases) {
            String alias = raw == null ? "" : raw.trim();
            if (alias.isEmpty()) {
                continue;
            }
            if (!seen.add(alias.toLowerCase(Locale.ROOT))) {
                throw ValidationException.field("aliases", "contains the duplicate entry '" + alias + "'");
            }
            Optional<SkillAlias> existing = skillAliasRepository.findByAliasIgnoreCase(alias);
            if (existing.isPresent() && !existing.get().getSkill().getId().equals(skill.getId())) {
                throw new ConflictException(
                        "Alias '" + alias + "' already belongs to skill '" + existing.get().getSkill().getCode() + "'");
            }
            skill.addAlias(alias);
        }
    }

    // ======================================================================
    // Technologies
    // ======================================================================

    @Transactional(readOnly = true)
    public PageResponse<TechnologyResponse> searchTechnologies(
            UUID skillId, boolean activeOnly, String search, Pageable pageable) {
        return PageResponse.from(
                technologyRepository.search(skillId, activeOnly, trimToNull(search), pageable),
                TechnologyResponse::from);
    }

    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    @Transactional
    public TechnologyResponse createTechnology(TechnologyRequest request) {
        if (technologyRepository.existsByCode(request.code())) {
            throw new ConflictException("A technology with code '" + request.code() + "' already exists");
        }
        Technology technology =
                new Technology(requireSkill(request.skillId()), request.code(), request.name().trim());
        technology.setVendor(trimToNull(request.vendor()));
        technology.setDescription(trimToNull(request.description()));
        technology.setActive(orDefault(request.active(), true));
        return TechnologyResponse.from(technologyRepository.save(technology));
    }

    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    @Transactional
    public TechnologyResponse updateTechnology(UUID id, TechnologyRequest request) {
        Technology technology =
                technologyRepository.findByIdWithSkill(id).orElseThrow(() -> NotFoundException.of("Technology"));
        if (technologyRepository.existsByCodeAndIdNot(request.code(), id)) {
            throw new ConflictException("A technology with code '" + request.code() + "' already exists");
        }
        technology.setSkill(requireSkill(request.skillId()));
        technology.setCode(request.code());
        technology.setName(request.name().trim());
        technology.setVendor(trimToNull(request.vendor()));
        technology.setDescription(trimToNull(request.description()));
        technology.setActive(orDefault(request.active(), technology.isActive()));
        return TechnologyResponse.from(technologyRepository.save(technology));
    }

    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    @Transactional
    public TechnologyResponse deactivateTechnology(UUID id) {
        Technology technology =
                technologyRepository.findByIdWithSkill(id).orElseThrow(() -> NotFoundException.of("Technology"));
        technology.setActive(false);
        return TechnologyResponse.from(technologyRepository.save(technology));
    }

    // ======================================================================
    // Role skill requirements
    // ======================================================================

    @Transactional(readOnly = true)
    public List<RoleSkillRequirementResponse> listRequirements(UUID jobRoleId) {
        requireJobRole(jobRoleId);
        return requirementRepository.findByJobRole(jobRoleId).stream()
                .map(RoleSkillRequirementResponse::from)
                .toList();
    }

    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    @Transactional
    public RoleSkillRequirementResponse upsertRequirement(UUID jobRoleId, RoleSkillRequirementRequest request) {
        JobRole role = requireJobRole(jobRoleId);
        Skill skill = requireSkill(request.skillId());
        validateExperienceWindow(request.minExperienceMonths(), request.maxExperienceMonths());

        // Upsert rather than create-only: the admin screen posts the full
        // desired state of a row, and the unique (role, skill) constraint
        // means a second create could only ever be a 409 the user has to
        // resolve by hand.
        RoleSkillRequirement requirement = requirementRepository
                .findByJobRoleIdAndSkillId(jobRoleId, request.skillId())
                .orElseGet(() -> new RoleSkillRequirement(role, skill));

        requirement.setImportance(orDefault(request.importance(), SkillImportance.CORE));
        requirement.setMinProficiency(orDefault(request.minProficiency(), ProficiencyLevel.BEGINNER));
        requirement.setMinExperienceMonths(orDefault(request.minExperienceMonths(), 0));
        requirement.setMaxExperienceMonths(request.maxExperienceMonths());
        requirement.setWeight(orDefault(request.weight(), BigDecimal.ONE));

        return RoleSkillRequirementResponse.from(requirementRepository.save(requirement));
    }

    /**
     * Detaches a skill from a role.
     *
     * <p>A hard delete, unlike the taxonomy entities: this row is a link, not
     * a referenced concept, so removing it loses no history.
     */
    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    @Transactional
    public void deleteRequirement(UUID jobRoleId, UUID skillId) {
        RoleSkillRequirement requirement = requirementRepository
                .findByJobRoleIdAndSkillId(jobRoleId, skillId)
                .orElseThrow(() -> NotFoundException.of("Role skill requirement"));
        requirementRepository.delete(requirement);
    }

    // ======================================================================
    // Experience bands
    // ======================================================================

    @Transactional(readOnly = true)
    public List<ExperienceBandResponse> listExperienceBands(boolean activeOnly) {
        return experienceBandRepository.findAllOrdered(activeOnly).stream()
                .map(ExperienceBandResponse::from)
                .toList();
    }

    /**
     * The band covering a given total experience.
     *
     * <p>Returns empty rather than throwing when nothing matches: bands are
     * administrator-configured and may legitimately leave a gap, and a report
     * with no seniority label is better than a failed assessment.
     */
    @Transactional(readOnly = true)
    public Optional<ExperienceBandResponse> resolveBand(int totalMonths) {
        List<ExperienceBand> matches = experienceBandRepository.findCandidatesFor(totalMonths);
        return matches.isEmpty() ? Optional.empty() : Optional.of(ExperienceBandResponse.from(matches.get(0)));
    }

    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    @Transactional
    public ExperienceBandResponse createExperienceBand(ExperienceBandRequest request) {
        if (experienceBandRepository.existsByCode(request.code())) {
            throw new ConflictException("An experience band with code '" + request.code() + "' already exists");
        }
        validateBandRange(request);
        validateNoBandOverlap(request, null);

        ExperienceBand band =
                new ExperienceBand(
                        request.code(),
                        request.name().trim(),
                        request.seniorityLabel().trim(),
                        request.minMonths(),
                        request.maxMonths());
        band.setDescription(trimToNull(request.description()));
        band.setDisplayOrder(orDefault(request.displayOrder(), 0));
        band.setActive(orDefault(request.active(), true));
        return ExperienceBandResponse.from(experienceBandRepository.save(band));
    }

    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    @Transactional
    public ExperienceBandResponse updateExperienceBand(UUID id, ExperienceBandRequest request) {
        ExperienceBand band = requireExperienceBand(id);
        if (experienceBandRepository.existsByCodeAndIdNot(request.code(), id)) {
            throw new ConflictException("An experience band with code '" + request.code() + "' already exists");
        }
        validateBandRange(request);
        validateNoBandOverlap(request, id);

        band.setCode(request.code());
        band.setName(request.name().trim());
        band.setSeniorityLabel(request.seniorityLabel().trim());
        band.setDescription(trimToNull(request.description()));
        band.setMinMonths(request.minMonths());
        band.setMaxMonths(request.maxMonths());
        band.setDisplayOrder(orDefault(request.displayOrder(), band.getDisplayOrder()));
        band.setActive(orDefault(request.active(), band.isActive()));
        return ExperienceBandResponse.from(experienceBandRepository.save(band));
    }

    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    @Transactional
    public ExperienceBandResponse deactivateExperienceBand(UUID id) {
        ExperienceBand band = requireExperienceBand(id);
        band.setActive(false);
        return ExperienceBandResponse.from(experienceBandRepository.save(band));
    }

    private void validateBandRange(ExperienceBandRequest request) {
        if (request.maxMonths() != null && request.maxMonths() <= request.minMonths()) {
            throw ValidationException.field("maxMonths", "must be greater than minMonths");
        }
    }

    /**
     * Rejects a band that would overlap an existing active band.
     *
     * <p>The schema cannot express this — a range constraint across rows needs
     * an exclusion constraint, which would not survive the H2 test database —
     * and an overlap is not harmless: two bands covering the same month means
     * the seniority a candidate is reported at depends on row order.
     */
    private void validateNoBandOverlap(ExperienceBandRequest request, UUID excludedId) {
        int newMin = request.minMonths();
        Integer newMax = request.maxMonths();

        for (ExperienceBand existing : experienceBandRepository.findAllOrdered(true)) {
            if (excludedId != null && existing.getId().equals(excludedId)) {
                continue;
            }
            boolean startsBeforeExistingEnds =
                    existing.getMaxMonths() == null || newMin < existing.getMaxMonths();
            boolean endsAfterExistingStarts = newMax == null || newMax > existing.getMinMonths();

            if (startsBeforeExistingEnds && endsAfterExistingStarts) {
                throw ValidationException.field(
                        "minMonths",
                        "overlaps the existing band '"
                                + existing.getCode()
                                + "' ("
                                + existing.getMinMonths()
                                + " to "
                                + (existing.getMaxMonths() == null ? "open-ended" : existing.getMaxMonths())
                                + " months)");
            }
        }
    }

    private void validateExperienceWindow(Integer min, Integer max) {
        if (max != null && min != null && max < min) {
            throw ValidationException.field(
                    "maxExperienceMonths", "must be greater than or equal to minExperienceMonths");
        }
    }

    // ======================================================================
    // Lookups shared across the sections above
    // ======================================================================

    /**
     * Reference lookups throw {@link UnknownReferenceException} rather than
     * {@link NotFoundException}: the resource the caller addressed exists — it
     * is a field inside their payload that points at nothing, which is a
     * different problem and carries a different error code.
     */
    private JobFamily requireJobFamily(UUID id) {
        return jobFamilyRepository
                .findById(id)
                .orElseThrow(() -> new UnknownReferenceException("Job family " + id + " does not exist"));
    }

    private JobRole requireJobRole(UUID id) {
        return jobRoleRepository
                .findByIdWithFamily(id)
                .orElseThrow(() -> new UnknownReferenceException("Job role " + id + " does not exist"));
    }

    private SkillCategory requireSkillCategory(UUID id) {
        return skillCategoryRepository
                .findById(id)
                .orElseThrow(() -> new UnknownReferenceException("Skill category " + id + " does not exist"));
    }

    private Skill requireSkill(UUID id) {
        return skillRepository
                .findById(id)
                .orElseThrow(() -> new UnknownReferenceException("Skill " + id + " does not exist"));
    }

    private ExperienceBand requireExperienceBand(UUID id) {
        return experienceBandRepository
                .findById(id)
                .orElseThrow(() -> NotFoundException.of("Experience band"));
    }

    /** Resolves skill ids in bulk, reporting every unknown id at once. */
    @Transactional(readOnly = true)
    public List<Skill> requireSkills(Set<UUID> ids) {
        if (ids.isEmpty()) {
            return List.of();
        }
        List<Skill> found = skillRepository.findByIdIn(ids);
        if (found.size() != ids.size()) {
            Set<UUID> foundIds = new LinkedHashSet<>(found.stream().map(Skill::getId).toList());
            List<UUID> missing = new ArrayList<>(ids);
            missing.removeAll(foundIds);
            throw new UnknownReferenceException("Unknown skill ids: " + missing);
        }
        return found;
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private static <T> T orDefault(T value, T fallback) {
        return value == null ? fallback : value;
    }
}
