package com.nextroundprep.document.entity;

import com.nextroundprep.catalog.entity.Skill;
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
import java.math.BigDecimal;
import java.util.UUID;

/** A skill the parser found in a job description, with how central it looked. */
@Entity
@Table(name = "job_description_skills")
public class JobDescriptionSkill {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "job_description_id", nullable = false)
    private JobDescription jobDescription;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "skill_id")
    private Skill skill;

    @Column(name = "raw_label", nullable = false, length = 200)
    private String rawLabel;

    @Enumerated(EnumType.STRING)
    @Column(name = "importance", nullable = false, length = 20)
    private SkillImportance importance = SkillImportance.CORE;

    @Column(name = "confidence", nullable = false, precision = 4, scale = 3)
    private BigDecimal confidence = new BigDecimal("0.500");

    @Column(name = "confirmed", nullable = false)
    private boolean confirmed = false;

    protected JobDescriptionSkill() {
        // for JPA
    }

    public JobDescriptionSkill(Skill skill, String rawLabel, BigDecimal confidence) {
        this.skill = skill;
        this.rawLabel = rawLabel;
        this.confidence = confidence;
    }

    public UUID getId() {
        return id;
    }

    public JobDescription getJobDescription() {
        return jobDescription;
    }

    public void setJobDescription(JobDescription jobDescription) {
        this.jobDescription = jobDescription;
    }

    public Skill getSkill() {
        return skill;
    }

    public String getRawLabel() {
        return rawLabel;
    }

    public SkillImportance getImportance() {
        return importance;
    }

    public void setImportance(SkillImportance importance) {
        this.importance = importance;
    }

    public BigDecimal getConfidence() {
        return confidence;
    }

    public boolean isConfirmed() {
        return confirmed;
    }

    public void setConfirmed(boolean confirmed) {
        this.confirmed = confirmed;
    }
}
