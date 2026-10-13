package com.nextroundprep.question.entity;

import com.nextroundprep.common.domain.CreationTimestampedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.util.UUID;

/**
 * An immutable snapshot of a question as it stood before an edit.
 *
 * <p>Stored as JSON rather than as a shadow table so the shape of a question
 * can evolve without rewriting history, and so an interview served last year
 * can always be reconstructed exactly as the candidate saw it.
 */
@Entity
@Table(name = "question_versions")
public class QuestionVersion extends CreationTimestampedEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "question_id", nullable = false)
    private Question question;

    @Column(name = "version", nullable = false)
    private int version;

    @Column(name = "snapshot_json", nullable = false, columnDefinition = "TEXT")
    private String snapshotJson;

    @Column(name = "change_summary", length = 1000)
    private String changeSummary;

    @Column(name = "created_by_user_id")
    private UUID createdByUserId;

    protected QuestionVersion() {
        // for JPA
    }

    public QuestionVersion(Question question, int version, String snapshotJson) {
        this.question = question;
        this.version = version;
        this.snapshotJson = snapshotJson;
    }

    public Question getQuestion() {
        return question;
    }

    public int getVersion() {
        return version;
    }

    public String getSnapshotJson() {
        return snapshotJson;
    }

    public String getChangeSummary() {
        return changeSummary;
    }

    public void setChangeSummary(String changeSummary) {
        this.changeSummary = changeSummary;
    }

    public UUID getCreatedByUserId() {
        return createdByUserId;
    }

    public void setCreatedByUserId(UUID createdByUserId) {
        this.createdByUserId = createdByUserId;
    }
}
