package com.nextroundprep.document.entity;

import com.nextroundprep.catalog.entity.Skill;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.util.UUID;

/**
 * A skill the parser believes it found in a résumé.
 *
 * <p>A <b>proposal</b>, not a fact. The candidate confirms or rejects each one
 * before the interview is generated (§7), because a keyword match on
 * "managed a team using Kubernetes" is not evidence that the candidate wants
 * to be tested on Kubernetes. {@code confirmed} and {@code rejected} are
 * separate flags rather than one tri-state so that "not yet decided" is
 * distinguishable from "decided no" — only the latter should suppress a
 * re-suggestion.
 */
@Entity
@Table(name = "parsed_resume_skills")
public class ParsedResumeSkill {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "resume_id", nullable = false)
    private Resume resume;

    /** Null when the text matched nothing in the catalogue. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "skill_id")
    private Skill skill;

    @Column(name = "raw_label", nullable = false, length = 200)
    private String rawLabel;

    @Column(name = "confidence", nullable = false, precision = 4, scale = 3)
    private BigDecimal confidence = new BigDecimal("0.500");

    @Column(name = "evidence_snippet", length = 1000)
    private String evidenceSnippet;

    @Column(name = "confirmed", nullable = false)
    private boolean confirmed = false;

    @Column(name = "rejected", nullable = false)
    private boolean rejected = false;

    protected ParsedResumeSkill() {
        // for JPA
    }

    public ParsedResumeSkill(Skill skill, String rawLabel, BigDecimal confidence) {
        this.skill = skill;
        this.rawLabel = rawLabel;
        this.confidence = confidence;
    }

    public UUID getId() {
        return id;
    }

    public Resume getResume() {
        return resume;
    }

    public void setResume(Resume resume) {
        this.resume = resume;
    }

    public Skill getSkill() {
        return skill;
    }

    public String getRawLabel() {
        return rawLabel;
    }

    public BigDecimal getConfidence() {
        return confidence;
    }

    public String getEvidenceSnippet() {
        return evidenceSnippet;
    }

    public void setEvidenceSnippet(String evidenceSnippet) {
        this.evidenceSnippet = evidenceSnippet;
    }

    public boolean isConfirmed() {
        return confirmed;
    }

    public boolean isRejected() {
        return rejected;
    }

    /** Accepting a proposal clears any earlier rejection, and vice versa. */
    public void decide(boolean accepted) {
        this.confirmed = accepted;
        this.rejected = !accepted;
    }
}
