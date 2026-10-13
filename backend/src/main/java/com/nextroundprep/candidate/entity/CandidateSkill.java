package com.nextroundprep.candidate.entity;

import com.nextroundprep.catalog.entity.ProficiencyLevel;
import com.nextroundprep.catalog.entity.Skill;
import com.nextroundprep.common.domain.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;

/**
 * A skill the candidate claims, with their own assessment of it.
 *
 * <p>Self-declared values are an input to question selection, never an
 * output: the platform measures proficiency itself and does not take the
 * candidate's word for it when scoring.
 */
@Entity
@Table(name = "candidate_skills")
public class CandidateSkill extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "candidate_profile_id", nullable = false)
    private CandidateProfile profile;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "skill_id", nullable = false)
    private Skill skill;

    @Enumerated(EnumType.STRING)
    @Column(name = "proficiency", nullable = false, length = 20)
    private ProficiencyLevel proficiency = ProficiencyLevel.BEGINNER;

    @Column(name = "years_experience", nullable = false, precision = 4, scale = 1)
    private BigDecimal yearsExperience = BigDecimal.ZERO;

    /** Optional 1-5 self rating; {@code null} means the candidate declined to rate. */
    @Column(name = "self_rating")
    private Integer selfRating;

    /** Whether the candidate wants this skill emphasised in generated interviews. */
    @Column(name = "focus", nullable = false)
    private boolean focus = false;

    protected CandidateSkill() {
        // for JPA
    }

    public CandidateSkill(CandidateProfile profile, Skill skill, ProficiencyLevel proficiency) {
        this.profile = profile;
        this.skill = skill;
        this.proficiency = proficiency;
    }

    public CandidateProfile getProfile() {
        return profile;
    }

    public Skill getSkill() {
        return skill;
    }

    public ProficiencyLevel getProficiency() {
        return proficiency;
    }

    public void setProficiency(ProficiencyLevel proficiency) {
        this.proficiency = proficiency;
    }

    public BigDecimal getYearsExperience() {
        return yearsExperience;
    }

    public void setYearsExperience(BigDecimal yearsExperience) {
        this.yearsExperience = yearsExperience;
    }

    public Integer getSelfRating() {
        return selfRating;
    }

    public void setSelfRating(Integer selfRating) {
        this.selfRating = selfRating;
    }

    public boolean isFocus() {
        return focus;
    }

    public void setFocus(boolean focus) {
        this.focus = focus;
    }
}
