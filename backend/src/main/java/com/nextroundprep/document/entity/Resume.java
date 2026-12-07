package com.nextroundprep.document.entity;

import com.nextroundprep.common.domain.CreationTimestampedEntity;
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
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * An uploaded résumé and whatever could be read out of it.
 *
 * <p>The extracted text is <b>untrusted content</b>. It is stored, shown back
 * to the candidate and matched against the skill catalogue, but it is never
 * interpolated into a prompt as instructions and never executed. The file
 * itself is kept outside the database under {@code nrp.storage.directory};
 * only its path and digest live here.
 */
@Entity
@Table(name = "resumes")
public class Resume extends CreationTimestampedEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "candidate_user_id", nullable = false)
    private User candidate;

    @Column(name = "original_filename", nullable = false, length = 300)
    private String originalFilename;

    @Column(name = "content_type", nullable = false, length = 150)
    private String contentType;

    @Column(name = "size_bytes", nullable = false)
    private long sizeBytes;

    @Column(name = "storage_path", nullable = false, length = 500)
    private String storagePath;

    /** Digest of the stored bytes, so a re-upload of the same file is recognisable. */
    @Column(name = "sha256", nullable = false, length = 64)
    private String sha256;

    @Enumerated(EnumType.STRING)
    @Column(name = "parse_status", nullable = false, length = 30)
    private ParseStatus parseStatus = ParseStatus.PENDING;

    @Column(name = "parse_error", length = 2000)
    private String parseError;

    @Column(name = "extracted_text", columnDefinition = "TEXT")
    private String extractedText;

    @Column(name = "detected_experience_months")
    private Integer detectedExperienceMonths;

    @Column(name = "parsed_at")
    private Instant parsedAt;

    @OneToMany(
            mappedBy = "resume",
            cascade = CascadeType.ALL,
            orphanRemoval = true,
            fetch = FetchType.LAZY)
    private List<ParsedResumeSkill> skills = new ArrayList<>();

    protected Resume() {
        // for JPA
    }

    public Resume(
            User candidate,
            String originalFilename,
            String contentType,
            long sizeBytes,
            String storagePath,
            String sha256) {
        this.candidate = candidate;
        this.originalFilename = originalFilename;
        this.contentType = contentType;
        this.sizeBytes = sizeBytes;
        this.storagePath = storagePath;
        this.sha256 = sha256;
    }

    public void addSkill(ParsedResumeSkill skill) {
        skill.setResume(this);
        skills.add(skill);
    }

    /** Records a successful extraction. */
    public void completeParse(String text, Integer experienceMonths) {
        this.extractedText = text;
        this.detectedExperienceMonths = experienceMonths;
        this.parseStatus = ParseStatus.COMPLETED;
        this.parseError = null;
        this.parsedAt = Instant.now();
    }

    /**
     * Records a failure.
     *
     * <p>The reason is kept so the candidate can be told why their upload was
     * ignored; "we couldn't read it" with no detail invites a pointless
     * re-upload of the same unreadable file.
     */
    public void failParse(ParseStatus status, String reason) {
        this.parseStatus = status;
        this.parseError = reason;
        this.parsedAt = Instant.now();
    }

    public boolean isOwnedBy(java.util.UUID userId) {
        return candidate != null && candidate.getId().equals(userId);
    }

    public User getCandidate() {
        return candidate;
    }

    public String getOriginalFilename() {
        return originalFilename;
    }

    public String getContentType() {
        return contentType;
    }

    public long getSizeBytes() {
        return sizeBytes;
    }

    public String getStoragePath() {
        return storagePath;
    }

    public String getSha256() {
        return sha256;
    }

    public ParseStatus getParseStatus() {
        return parseStatus;
    }

    public String getParseError() {
        return parseError;
    }

    public String getExtractedText() {
        return extractedText;
    }

    public Integer getDetectedExperienceMonths() {
        return detectedExperienceMonths;
    }

    public Instant getParsedAt() {
        return parsedAt;
    }

    public List<ParsedResumeSkill> getSkills() {
        return skills;
    }
}
