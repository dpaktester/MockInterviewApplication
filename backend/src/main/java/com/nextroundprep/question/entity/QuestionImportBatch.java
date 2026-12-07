package com.nextroundprep.question.entity;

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
 * The record of one bulk upload.
 *
 * <p>Persisted even for a dry run, so an administrator can review exactly
 * what would have happened before committing to it.
 */
@Entity
@Table(name = "question_import_batches")
public class QuestionImportBatch extends CreationTimestampedEntity {

    @Column(name = "filename", nullable = false, length = 300)
    private String filename;

    @Enumerated(EnumType.STRING)
    @Column(name = "format", nullable = false, length = 20)
    private ImportFormat format;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    private ImportStatus status = ImportStatus.PENDING;

    @Column(name = "total_rows", nullable = false)
    private int totalRows = 0;

    @Column(name = "imported_count", nullable = false)
    private int importedCount = 0;

    @Column(name = "failed_count", nullable = false)
    private int failedCount = 0;

    @Column(name = "duplicate_count", nullable = false)
    private int duplicateCount = 0;

    @Column(name = "dry_run", nullable = false)
    private boolean dryRun = false;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "uploaded_by_user_id")
    private User uploadedBy;

    @Column(name = "completed_at")
    private Instant completedAt;

    @OneToMany(
            mappedBy = "batch",
            cascade = CascadeType.ALL,
            orphanRemoval = true,
            fetch = FetchType.LAZY)
    private List<QuestionImportError> errors = new ArrayList<>();

    protected QuestionImportBatch() {
        // for JPA
    }

    public QuestionImportBatch(String filename, ImportFormat format, boolean dryRun, User uploadedBy) {
        this.filename = filename;
        this.format = format;
        this.dryRun = dryRun;
        this.uploadedBy = uploadedBy;
    }

    public void addError(QuestionImportError error) {
        errors.add(error);
    }

    public String getFilename() {
        return filename;
    }

    public ImportFormat getFormat() {
        return format;
    }

    public ImportStatus getStatus() {
        return status;
    }

    public void setStatus(ImportStatus status) {
        this.status = status;
    }

    public int getTotalRows() {
        return totalRows;
    }

    public void setTotalRows(int totalRows) {
        this.totalRows = totalRows;
    }

    public int getImportedCount() {
        return importedCount;
    }

    public void setImportedCount(int importedCount) {
        this.importedCount = importedCount;
    }

    public int getFailedCount() {
        return failedCount;
    }

    public void setFailedCount(int failedCount) {
        this.failedCount = failedCount;
    }

    public int getDuplicateCount() {
        return duplicateCount;
    }

    public void setDuplicateCount(int duplicateCount) {
        this.duplicateCount = duplicateCount;
    }

    public boolean isDryRun() {
        return dryRun;
    }

    public User getUploadedBy() {
        return uploadedBy;
    }

    public Instant getCompletedAt() {
        return completedAt;
    }

    public void setCompletedAt(Instant completedAt) {
        this.completedAt = completedAt;
    }

    public List<QuestionImportError> getErrors() {
        return errors;
    }
}
