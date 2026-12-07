package com.nextroundprep.document.entity;

import com.nextroundprep.catalog.entity.JobRole;
import com.nextroundprep.common.domain.BaseEntity;
import com.nextroundprep.organization.entity.Organization;
import com.nextroundprep.user.entity.User;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * A target job description, pasted as text or extracted from an upload.
 *
 * <p>Like a résumé, the text is untrusted and is used only for skill matching
 * and display. {@code shared} opts a description into organisation-wide
 * visibility; the default is private to its owner, because the safe default
 * for a document someone uploaded is that only they can see it.
 */
@Entity
@Table(name = "job_descriptions")
public class JobDescription extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "owner_user_id", nullable = false)
    private User owner;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "organization_id")
    private Organization organization;

    @Column(name = "title", nullable = false, length = 250)
    private String title;

    @Column(name = "company", length = 200)
    private String company;

    @Enumerated(EnumType.STRING)
    @Column(name = "source_type", nullable = false, length = 20)
    private JobDescriptionSource sourceType = JobDescriptionSource.TEXT;

    @Column(name = "original_filename", length = 300)
    private String originalFilename;

    @Column(name = "content_type", length = 150)
    private String contentType;

    @Column(name = "size_bytes")
    private Long sizeBytes;

    @Column(name = "storage_path", length = 500)
    private String storagePath;

    @Column(name = "raw_text", nullable = false, columnDefinition = "TEXT")
    private String rawText;

    @Enumerated(EnumType.STRING)
    @Column(name = "parse_status", nullable = false, length = 30)
    private ParseStatus parseStatus = ParseStatus.PENDING;

    @Column(name = "parse_error", length = 2000)
    private String parseError;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "job_role_id")
    private JobRole jobRole;

    @Column(name = "min_experience_months")
    private Integer minExperienceMonths;

    @Column(name = "max_experience_months")
    private Integer maxExperienceMonths;

    @Column(name = "shared", nullable = false)
    private boolean shared = false;

    @OneToMany(
            mappedBy = "jobDescription",
            cascade = CascadeType.ALL,
            orphanRemoval = true,
            fetch = FetchType.LAZY)
    private List<JobDescriptionSkill> skills = new ArrayList<>();

    protected JobDescription() {
        // for JPA
    }

    public JobDescription(User owner, String title, String rawText) {
        this.owner = owner;
        this.title = title;
        this.rawText = rawText;
    }

    public void addSkill(JobDescriptionSkill skill) {
        skill.setJobDescription(this);
        skills.add(skill);
    }

    public boolean isOwnedBy(UUID userId) {
        return owner != null && owner.getId().equals(userId);
    }

    public User getOwner() {
        return owner;
    }

    public Organization getOrganization() {
        return organization;
    }

    public void setOrganization(Organization organization) {
        this.organization = organization;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getCompany() {
        return company;
    }

    public void setCompany(String company) {
        this.company = company;
    }

    public JobDescriptionSource getSourceType() {
        return sourceType;
    }

    public void setSourceType(JobDescriptionSource sourceType) {
        this.sourceType = sourceType;
    }

    public String getOriginalFilename() {
        return originalFilename;
    }

    public void setOriginalFilename(String originalFilename) {
        this.originalFilename = originalFilename;
    }

    public String getContentType() {
        return contentType;
    }

    public void setContentType(String contentType) {
        this.contentType = contentType;
    }

    public Long getSizeBytes() {
        return sizeBytes;
    }

    public void setSizeBytes(Long sizeBytes) {
        this.sizeBytes = sizeBytes;
    }

    public String getStoragePath() {
        return storagePath;
    }

    public void setStoragePath(String storagePath) {
        this.storagePath = storagePath;
    }

    public String getRawText() {
        return rawText;
    }

    public void setRawText(String rawText) {
        this.rawText = rawText;
    }

    public ParseStatus getParseStatus() {
        return parseStatus;
    }

    public void setParseStatus(ParseStatus parseStatus) {
        this.parseStatus = parseStatus;
    }

    public String getParseError() {
        return parseError;
    }

    public void setParseError(String parseError) {
        this.parseError = parseError;
    }

    public JobRole getJobRole() {
        return jobRole;
    }

    public void setJobRole(JobRole jobRole) {
        this.jobRole = jobRole;
    }

    public Integer getMinExperienceMonths() {
        return minExperienceMonths;
    }

    public void setMinExperienceMonths(Integer minExperienceMonths) {
        this.minExperienceMonths = minExperienceMonths;
    }

    public Integer getMaxExperienceMonths() {
        return maxExperienceMonths;
    }

    public void setMaxExperienceMonths(Integer maxExperienceMonths) {
        this.maxExperienceMonths = maxExperienceMonths;
    }

    public boolean isShared() {
        return shared;
    }

    public void setShared(boolean shared) {
        this.shared = shared;
    }

    public List<JobDescriptionSkill> getSkills() {
        return skills;
    }
}
