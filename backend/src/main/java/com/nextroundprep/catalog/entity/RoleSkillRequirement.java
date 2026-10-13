package com.nextroundprep.catalog.entity;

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

/**
 * States that a job role requires a skill, and how much of it.
 *
 * <p>This is the join that lets the platform build an interview from a role
 * alone: pick the role, read its requirements, and the skill mix, minimum
 * depth and relative weights all follow.
 */
@Entity
@Table(name = "role_skill_requirements")
public class RoleSkillRequirement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "job_role_id", nullable = false)
    private JobRole jobRole;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "skill_id", nullable = false)
    private Skill skill;

    @Enumerated(EnumType.STRING)
    @Column(name = "importance", nullable = false, length = 20)
    private SkillImportance importance = SkillImportance.CORE;

    @Enumerated(EnumType.STRING)
    @Column(name = "min_proficiency", nullable = false, length = 20)
    private ProficiencyLevel minProficiency = ProficiencyLevel.BEGINNER;

    /**
     * Experience window in which this requirement applies.
     *
     * <p>A role can need different things from a junior and a principal; the
     * window lets one role definition express both instead of forcing a
     * separate role per seniority. {@code null} max means open-ended.
     */
    @Column(name = "min_experience_months", nullable = false)
    private int minExperienceMonths = 0;

    @Column(name = "max_experience_months")
    private Integer maxExperienceMonths;

    /** Relative share of the question budget. Normalised at scoring time. */
    @Column(name = "weight", nullable = false, precision = 5, scale = 2)
    private BigDecimal weight = BigDecimal.ONE;

    protected RoleSkillRequirement() {
        // for JPA
    }

    public RoleSkillRequirement(JobRole jobRole, Skill skill) {
        this.jobRole = jobRole;
        this.skill = skill;
    }

    /**
     * True when a candidate with {@code totalMonths} of experience falls in
     * this requirement's window.
     *
     * <p>Lower bound inclusive, upper bound exclusive — the same convention as
     * {@link ExperienceBand}, so adjacent windows tile without overlapping.
     */
    public boolean appliesTo(int totalMonths) {
        if (totalMonths < minExperienceMonths) {
            return false;
        }
        return maxExperienceMonths == null || totalMonths < maxExperienceMonths;
    }

    public UUID getId() {
        return id;
    }

    public JobRole getJobRole() {
        return jobRole;
    }

    public void setJobRole(JobRole jobRole) {
        this.jobRole = jobRole;
    }

    public Skill getSkill() {
        return skill;
    }

    public void setSkill(Skill skill) {
        this.skill = skill;
    }

    public SkillImportance getImportance() {
        return importance;
    }

    public void setImportance(SkillImportance importance) {
        this.importance = importance;
    }

    public ProficiencyLevel getMinProficiency() {
        return minProficiency;
    }

    public void setMinProficiency(ProficiencyLevel minProficiency) {
        this.minProficiency = minProficiency;
    }

    public int getMinExperienceMonths() {
        return minExperienceMonths;
    }

    public void setMinExperienceMonths(int minExperienceMonths) {
        this.minExperienceMonths = minExperienceMonths;
    }

    public Integer getMaxExperienceMonths() {
        return maxExperienceMonths;
    }

    public void setMaxExperienceMonths(Integer maxExperienceMonths) {
        this.maxExperienceMonths = maxExperienceMonths;
    }

    public BigDecimal getWeight() {
        return weight;
    }

    public void setWeight(BigDecimal weight) {
        this.weight = weight;
    }
}
