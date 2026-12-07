package com.nextroundprep.assessment.entity;

import com.nextroundprep.catalog.entity.JobRole;
import com.nextroundprep.common.domain.BaseEntity;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * A reusable interview shape: how long, which sections, and how the three
 * assessment types are weighted against each other.
 */
@Entity
@Table(name = "assessment_templates")
public class AssessmentTemplate extends BaseEntity {

    @Column(name = "name", nullable = false, length = 200)
    private String name;

    @Column(name = "description", length = 2000)
    private String description;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "job_role_id")
    private JobRole jobRole;

    @Column(name = "organization_id")
    private UUID organizationId;

    @Column(name = "total_duration_minutes", nullable = false)
    private int totalDurationMinutes = 60;

    @Column(name = "objective_weight", nullable = false, precision = 5, scale = 2)
    private BigDecimal objectiveWeight = new BigDecimal("30.00");

    @Column(name = "coding_weight", nullable = false, precision = 5, scale = 2)
    private BigDecimal codingWeight = new BigDecimal("50.00");

    @Column(name = "behavioral_weight", nullable = false, precision = 5, scale = 2)
    private BigDecimal behavioralWeight = new BigDecimal("20.00");

    @Column(name = "adaptive", nullable = false)
    private boolean adaptive = false;

    @Column(name = "negative_marking", nullable = false)
    private boolean negativeMarking = false;

    @Column(name = "negative_marking_factor", nullable = false, precision = 4, scale = 3)
    private BigDecimal negativeMarkingFactor = new BigDecimal("0.250");

    @Column(name = "allow_review", nullable = false)
    private boolean allowReview = true;

    /** Whether a question the candidate has already seen may be served again. */
    @Column(name = "allow_question_reuse", nullable = false)
    private boolean allowQuestionReuse = false;

    @Column(name = "active", nullable = false)
    private boolean active = true;

    @Column(name = "created_by_user_id")
    private UUID createdByUserId;

    @OneToMany(mappedBy = "template", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("displayOrder asc")
    private List<AssessmentSection> sections = new ArrayList<>();

    protected AssessmentTemplate() {
        // for JPA
    }

    public AssessmentTemplate(String name) {
        this.name = name;
    }

    public void addSection(AssessmentSection section) {
        sections.add(section);
    }

    public void clearSections() {
        sections.clear();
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

    public JobRole getJobRole() {
        return jobRole;
    }

    public void setJobRole(JobRole jobRole) {
        this.jobRole = jobRole;
    }

    public UUID getOrganizationId() {
        return organizationId;
    }

    public void setOrganizationId(UUID organizationId) {
        this.organizationId = organizationId;
    }

    public int getTotalDurationMinutes() {
        return totalDurationMinutes;
    }

    public void setTotalDurationMinutes(int totalDurationMinutes) {
        this.totalDurationMinutes = totalDurationMinutes;
    }

    public BigDecimal getObjectiveWeight() {
        return objectiveWeight;
    }

    public void setObjectiveWeight(BigDecimal objectiveWeight) {
        this.objectiveWeight = objectiveWeight;
    }

    public BigDecimal getCodingWeight() {
        return codingWeight;
    }

    public void setCodingWeight(BigDecimal codingWeight) {
        this.codingWeight = codingWeight;
    }

    public BigDecimal getBehavioralWeight() {
        return behavioralWeight;
    }

    public void setBehavioralWeight(BigDecimal behavioralWeight) {
        this.behavioralWeight = behavioralWeight;
    }

    public boolean isAdaptive() {
        return adaptive;
    }

    public void setAdaptive(boolean adaptive) {
        this.adaptive = adaptive;
    }

    public boolean isNegativeMarking() {
        return negativeMarking;
    }

    public void setNegativeMarking(boolean negativeMarking) {
        this.negativeMarking = negativeMarking;
    }

    public BigDecimal getNegativeMarkingFactor() {
        return negativeMarkingFactor;
    }

    public void setNegativeMarkingFactor(BigDecimal negativeMarkingFactor) {
        this.negativeMarkingFactor = negativeMarkingFactor;
    }

    public boolean isAllowReview() {
        return allowReview;
    }

    public void setAllowReview(boolean allowReview) {
        this.allowReview = allowReview;
    }

    public boolean isAllowQuestionReuse() {
        return allowQuestionReuse;
    }

    public void setAllowQuestionReuse(boolean allowQuestionReuse) {
        this.allowQuestionReuse = allowQuestionReuse;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public UUID getCreatedByUserId() {
        return createdByUserId;
    }

    public void setCreatedByUserId(UUID createdByUserId) {
        this.createdByUserId = createdByUserId;
    }

    public List<AssessmentSection> getSections() {
        return sections;
    }
}
