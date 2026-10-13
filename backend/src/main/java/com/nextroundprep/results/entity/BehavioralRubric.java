package com.nextroundprep.results.entity;

import com.nextroundprep.common.domain.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.math.BigDecimal;

/**
 * One observable, job-related competency a behavioral answer is marked against.
 *
 * <p>Rubrics describe <em>what the candidate did or said</em> — structure,
 * ownership, measurable outcome. Nothing here infers personality, emotion or
 * any protected characteristic, and no field exists that could carry one.
 */
@Entity
@Table(name = "behavioral_rubrics")
public class BehavioralRubric extends BaseEntity {

    @Column(name = "code", nullable = false, length = 60, unique = true)
    private String code;

    @Column(name = "competency", nullable = false, length = 120)
    private String competency;

    @Column(name = "name", nullable = false, length = 200)
    private String name;

    @Column(name = "description", length = 2000)
    private String description;

    @Column(name = "max_score", nullable = false, precision = 6, scale = 2)
    private BigDecimal maxScore = new BigDecimal("5.00");

    /** Level descriptors, stored as JSON so a rubric can be edited without a migration. */
    @Column(name = "criteria_json", columnDefinition = "TEXT")
    private String criteriaJson;

    @Column(name = "active", nullable = false)
    private boolean active = true;

    protected BehavioralRubric() {
        // for JPA
    }

    public BehavioralRubric(String code, String competency, String name) {
        this.code = code;
        this.competency = competency;
        this.name = name;
    }

    public String getCode() {
        return code;
    }

    public void setCode(String code) {
        this.code = code;
    }

    public String getCompetency() {
        return competency;
    }

    public void setCompetency(String competency) {
        this.competency = competency;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public BigDecimal getMaxScore() {
        return maxScore;
    }

    public void setMaxScore(BigDecimal maxScore) {
        this.maxScore = maxScore;
    }

    public String getCriteriaJson() {
        return criteriaJson;
    }

    public void setCriteriaJson(String criteriaJson) {
        this.criteriaJson = criteriaJson;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }
}
