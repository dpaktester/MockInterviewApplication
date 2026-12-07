package com.nextroundprep.coding.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/**
 * A model solution. Pure answer key: administrator-only, never exposed on any
 * candidate-facing endpoint, and never included in a challenge projection.
 */
@Entity
@Table(name = "reference_solutions")
public class ReferenceSolution {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "coding_challenge_id", nullable = false)
    private CodingChallenge challenge;

    @Enumerated(EnumType.STRING)
    @Column(name = "language", nullable = false, length = 30)
    private CodeLanguage language;

    @Column(name = "source_code", nullable = false, columnDefinition = "TEXT")
    private String sourceCode;

    @Column(name = "notes", columnDefinition = "TEXT")
    private String notes;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    protected ReferenceSolution() {
        // for JPA
    }

    public ReferenceSolution(
            CodingChallenge challenge, CodeLanguage language, String sourceCode) {
        this.challenge = challenge;
        this.language = language;
        this.sourceCode = sourceCode;
    }

    public UUID getId() {
        return id;
    }

    public CodingChallenge getChallenge() {
        return challenge;
    }

    public CodeLanguage getLanguage() {
        return language;
    }

    public String getSourceCode() {
        return sourceCode;
    }

    public void setSourceCode(String sourceCode) {
        this.sourceCode = sourceCode;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
