package com.nextroundprep.document.service;

import com.nextroundprep.catalog.repository.JobRoleRepository;
import com.nextroundprep.common.dto.PageResponse;
import com.nextroundprep.common.exception.NotFoundException;
import com.nextroundprep.common.exception.UnknownReferenceException;
import com.nextroundprep.common.exception.UnsupportedFormatException;
import com.nextroundprep.common.exception.ValidationException;
import com.nextroundprep.document.dto.JobDescriptionRequest;
import com.nextroundprep.document.dto.JobDescriptionResponse;
import com.nextroundprep.document.entity.JobDescription;
import com.nextroundprep.document.entity.JobDescriptionSkill;
import com.nextroundprep.document.entity.JobDescriptionSource;
import com.nextroundprep.document.entity.ParseStatus;
import com.nextroundprep.document.entity.SkillImportance;
import com.nextroundprep.document.repository.JobDescriptionRepository;
import com.nextroundprep.security.AppUserPrincipal;
import com.nextroundprep.user.entity.User;
import com.nextroundprep.user.repository.UserRepository;
import java.math.BigDecimal;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

/**
 * Job descriptions, pasted or uploaded.
 *
 * <p>Visibility is the interesting part. A description is private to whoever
 * created it unless they explicitly share it, at which point it becomes
 * readable across their organisation. An account with no organisation can
 * still set the flag, but nothing widens as a result — sharing into "no
 * organisation" must not mean sharing with every other unaffiliated account,
 * which is why the repository query refuses to match a null organisation
 * against a null organisation.
 *
 * <p>Unlike a résumé, the first {@code CORE} skills are taken from the
 * description's own emphasis rather than the candidate's confirmation: a job
 * description is a statement about the role, not about the person, so there
 * is nobody to ask.
 */
@Service
public class JobDescriptionService {

    /** Above this the mention is treated as central to the role. */
    private static final BigDecimal CORE_THRESHOLD = new BigDecimal("0.700");

    private static final int MAX_TEXT_CHARS = 100_000;

    private final JobDescriptionRepository descriptions;
    private final UserRepository users;
    private final JobRoleRepository jobRoles;
    private final DocumentStorageService storage;
    private final TextExtractor extractor;
    private final SkillExtractor skillExtractor;

    public JobDescriptionService(
            JobDescriptionRepository descriptions,
            UserRepository users,
            JobRoleRepository jobRoles,
            DocumentStorageService storage,
            TextExtractor extractor,
            SkillExtractor skillExtractor) {
        this.descriptions = descriptions;
        this.users = users;
        this.jobRoles = jobRoles;
        this.storage = storage;
        this.extractor = extractor;
        this.skillExtractor = skillExtractor;
    }

    @Transactional
    public JobDescriptionResponse create(JobDescriptionRequest request, AppUserPrincipal principal) {
        User owner = users.getReferenceById(principal.id());
        JobDescription description =
                new JobDescription(owner, request.title(), truncate(request.rawText()));
        description.setCompany(request.company());
        description.setSourceType(JobDescriptionSource.TEXT);
        description.setOrganization(owner.getOrganization());
        description.setShared(Boolean.TRUE.equals(request.shared()));
        applyRole(description, request.jobRoleId());
        applyExperienceRange(description, request.minExperienceMonths(), request.maxExperienceMonths());
        matchSkills(description, description.getRawText());
        description.setParseStatus(ParseStatus.COMPLETED);

        return JobDescriptionResponse.detail(descriptions.save(description), principal.id());
    }

    @Transactional
    public JobDescriptionResponse upload(
            MultipartFile file, String title, AppUserPrincipal principal) {

        DocumentStorageService.StoredFile stored = storage.store(file, "job-descriptions");
        User owner = users.getReferenceById(principal.id());

        String text;
        String parseError = null;
        ParseStatus status = ParseStatus.COMPLETED;
        try {
            text = extractor.extract(stored.content(), file.getContentType());
            if (text.isBlank()) {
                status = ParseStatus.UNSUPPORTED;
                parseError = "No text could be read from the file";
            }
        } catch (UnsupportedFormatException e) {
            text = "";
            status = ParseStatus.FAILED;
            parseError = e.getMessage();
        }

        // raw_text is NOT NULL, and an empty string is the honest value for a
        // document nothing could be read from; parse_status carries the why.
        JobDescription description =
                new JobDescription(
                        owner,
                        title == null || title.isBlank() ? stored.originalFilename() : title.trim(),
                        truncate(text));
        description.setOrganization(owner.getOrganization());
        description.setSourceType(sourceOf(stored.content(), file.getContentType()));
        description.setOriginalFilename(stored.originalFilename());
        description.setContentType(file.getContentType());
        description.setSizeBytes(stored.size());
        description.setStoragePath(stored.storagePath());
        description.setParseStatus(status);
        description.setParseError(parseError);
        if (status == ParseStatus.COMPLETED) {
            matchSkills(description, text);
        }

        return JobDescriptionResponse.detail(descriptions.save(description), principal.id());
    }

    @Transactional(readOnly = true)
    public PageResponse<JobDescriptionResponse> list(AppUserPrincipal principal, Pageable pageable) {
        UUID organizationId =
                users.findById(principal.id())
                        .map(User::getOrganization)
                        .map(organization -> organization.getId())
                        .orElse(null);
        return PageResponse.from(
                descriptions.findVisible(principal.id(), organizationId, pageable),
                description -> JobDescriptionResponse.summary(description, principal.id()));
    }

    @Transactional(readOnly = true)
    public JobDescriptionResponse get(UUID id, AppUserPrincipal principal) {
        return JobDescriptionResponse.detail(requireReadable(id, principal), principal.id());
    }

    @Transactional
    public JobDescriptionResponse update(
            UUID id, JobDescriptionRequest request, AppUserPrincipal principal) {

        JobDescription description = requireOwned(id, principal);
        description.setTitle(request.title());
        description.setCompany(request.company());
        applyRole(description, request.jobRoleId());
        applyExperienceRange(description, request.minExperienceMonths(), request.maxExperienceMonths());
        if (request.shared() != null) {
            description.setShared(request.shared());
        }

        // Re-matching only when the text actually changed keeps a candidate's
        // confirmed flags from being silently reset by an unrelated edit.
        String incoming = truncate(request.rawText());
        if (!incoming.equals(description.getRawText())) {
            description.setRawText(incoming);
            description.getSkills().clear();
            matchSkills(description, incoming);
        }
        return JobDescriptionResponse.detail(descriptions.save(description), principal.id());
    }

    @Transactional
    public void delete(UUID id, AppUserPrincipal principal) {
        JobDescription description = requireOwned(id, principal);
        String path = description.getStoragePath();
        descriptions.delete(description);
        storage.delete(path);
    }

    // --- internals --------------------------------------------------------

    private void matchSkills(JobDescription description, String text) {
        skillExtractor
                .extract(text)
                .forEach(
                        match -> {
                            JobDescriptionSkill skill =
                                    new JobDescriptionSkill(
                                            match.skill(), match.rawLabel(), match.confidence());
                            skill.setImportance(
                                    match.confidence().compareTo(CORE_THRESHOLD) >= 0
                                            ? SkillImportance.CORE
                                            : SkillImportance.SECONDARY);
                            description.addSkill(skill);
                        });
    }

    private void applyRole(JobDescription description, UUID jobRoleId) {
        if (jobRoleId == null) {
            description.setJobRole(null);
            return;
        }
        description.setJobRole(
                jobRoles
                        .findById(jobRoleId)
                        .orElseThrow(() -> new UnknownReferenceException("Unknown job role")));
    }

    private void applyExperienceRange(JobDescription description, Integer min, Integer max) {
        if (min != null && min < 0) {
            throw ValidationException.field("minExperienceMonths", "Cannot be negative");
        }
        if (max != null && max < 0) {
            throw ValidationException.field("maxExperienceMonths", "Cannot be negative");
        }
        if (min != null && max != null && min > max) {
            throw ValidationException.field(
                    "maxExperienceMonths", "Must be at least the minimum experience");
        }
        description.setMinExperienceMonths(min);
        description.setMaxExperienceMonths(max);
    }

    private JobDescriptionSource sourceOf(byte[] content, String contentType) {
        return switch (extractor.detect(content, contentType)) {
            case PDF -> JobDescriptionSource.PDF;
            case DOCX -> JobDescriptionSource.DOCX;
            case PLAIN_TEXT -> JobDescriptionSource.TEXT;
        };
    }

    private String truncate(String text) {
        String value = text == null ? "" : text;
        return value.length() > MAX_TEXT_CHARS ? value.substring(0, MAX_TEXT_CHARS) : value;
    }

    private JobDescription requireReadable(UUID id, AppUserPrincipal principal) {
        JobDescription description =
                descriptions
                        .findDetailById(id)
                        .orElseThrow(() -> NotFoundException.of("Job description"));
        if (description.isOwnedBy(principal.id())) {
            return description;
        }
        boolean sharedWithViewer =
                description.isShared()
                        && description.getOrganization() != null
                        && users.findById(principal.id())
                                .map(User::getOrganization)
                                .map(organization -> organization.getId())
                                .filter(description.getOrganization().getId()::equals)
                                .isPresent();
        if (sharedWithViewer || principal.isAdmin()) {
            return description;
        }
        throw NotFoundException.of("Job description");
    }

    /**
     * Only the owner may change or remove a description — a shared one is
     * readable by colleagues, not editable by them.
     */
    private JobDescription requireOwned(UUID id, AppUserPrincipal principal) {
        JobDescription description =
                descriptions
                        .findDetailById(id)
                        .orElseThrow(() -> NotFoundException.of("Job description"));
        if (!description.isOwnedBy(principal.id()) && !principal.isAdmin()) {
            throw NotFoundException.of("Job description");
        }
        return description;
    }
}
