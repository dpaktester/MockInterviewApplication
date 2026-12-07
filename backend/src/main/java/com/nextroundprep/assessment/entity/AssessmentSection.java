package com.nextroundprep.assessment.entity;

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

/** One section of a reusable template. */
@Entity
@Table(name = "assessment_sections")
public class AssessmentSection {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "template_id", nullable = false)
    private AssessmentTemplate template;

    @Enumerated(EnumType.STRING)
    @Column(name = "section_type", nullable = false, length = 20)
    private SectionType sectionType;

    @Column(name = "title", nullable = false, length = 200)
    private String title;

    @Column(name = "display_order", nullable = false)
    private int displayOrder = 0;

    @Column(name = "question_count", nullable = false)
    private int questionCount = 10;

    @Column(name = "duration_minutes", nullable = false)
    private int durationMinutes = 20;

    @Column(name = "weight", nullable = false, precision = 5, scale = 2)
    private BigDecimal weight = BigDecimal.ONE;

    /** Optional override of the difficulty mix, as a JSON object. */
    @Column(name = "difficulty_distribution_json", columnDefinition = "TEXT")
    private String difficultyDistributionJson;

    @Column(name = "skill_filter_json", columnDefinition = "TEXT")
    private String skillFilterJson;

    protected AssessmentSection() {
        // for JPA
    }

    public AssessmentSection(AssessmentTemplate template, SectionType sectionType, String title) {
        this.template = template;
        this.sectionType = sectionType;
        this.title = title;
    }

    public UUID getId() {
        return id;
    }

    public AssessmentTemplate getTemplate() {
        return template;
    }

    public SectionType getSectionType() {
        return sectionType;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public int getDisplayOrder() {
        return displayOrder;
    }

    public void setDisplayOrder(int displayOrder) {
        this.displayOrder = displayOrder;
    }

    public int getQuestionCount() {
        return questionCount;
    }

    public void setQuestionCount(int questionCount) {
        this.questionCount = questionCount;
    }

    public int getDurationMinutes() {
        return durationMinutes;
    }

    public void setDurationMinutes(int durationMinutes) {
        this.durationMinutes = durationMinutes;
    }

    public BigDecimal getWeight() {
        return weight;
    }

    public void setWeight(BigDecimal weight) {
        this.weight = weight;
    }

    public String getDifficultyDistributionJson() {
        return difficultyDistributionJson;
    }

    public void setDifficultyDistributionJson(String difficultyDistributionJson) {
        this.difficultyDistributionJson = difficultyDistributionJson;
    }

    public String getSkillFilterJson() {
        return skillFilterJson;
    }

    public void setSkillFilterJson(String skillFilterJson) {
        this.skillFilterJson = skillFilterJson;
    }
}
