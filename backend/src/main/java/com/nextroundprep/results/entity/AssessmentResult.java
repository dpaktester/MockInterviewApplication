package com.nextroundprep.results.entity;

import com.nextroundprep.assessment.entity.AssessmentSession;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * The computed outcome of one interview, recomputed idempotently from the
 * answers rather than accumulated as the candidate goes.
 *
 * <p>{@code calculationBreakdownJson} holds the full derivation so the UI can
 * show <em>how</em> the overall score was reached — including which section
 * weights were normalised away because the section was not selected. A score a
 * candidate cannot interrogate is not feedback.
 */
@Entity
@Table(name = "assessment_results")
public class AssessmentResult {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "session_id", nullable = false, unique = true)
    private AssessmentSession session;

    @Column(name = "overall_score", nullable = false, precision = 8, scale = 3)
    private BigDecimal overallScore = BigDecimal.ZERO;

    @Column(name = "overall_percentage", nullable = false, precision = 6, scale = 3)
    private BigDecimal overallPercentage = BigDecimal.ZERO;

    @Column(name = "objective_score", precision = 8, scale = 3)
    private BigDecimal objectiveScore;

    @Column(name = "objective_max", precision = 8, scale = 3)
    private BigDecimal objectiveMax;

    @Column(name = "coding_score", precision = 8, scale = 3)
    private BigDecimal codingScore;

    @Column(name = "coding_max", precision = 8, scale = 3)
    private BigDecimal codingMax;

    @Column(name = "behavioral_score", precision = 8, scale = 3)
    private BigDecimal behavioralScore;

    @Column(name = "behavioral_max", precision = 8, scale = 3)
    private BigDecimal behavioralMax;

    @Column(name = "coding_test_pass_rate", precision = 6, scale = 3)
    private BigDecimal codingTestPassRate;

    @Enumerated(EnumType.STRING)
    @Column(name = "readiness_level", nullable = false, length = 30)
    private ReadinessLevel readinessLevel = ReadinessLevel.DEVELOPING;

    @Column(name = "total_time_seconds", nullable = false)
    private int totalTimeSeconds = 0;

    @Column(name = "questions_attempted", nullable = false)
    private int questionsAttempted = 0;

    @Column(name = "questions_total", nullable = false)
    private int questionsTotal = 0;

    @Column(name = "weights_applied_json", columnDefinition = "TEXT")
    private String weightsAppliedJson;

    @Column(name = "calculation_breakdown_json", columnDefinition = "TEXT")
    private String calculationBreakdownJson;

    @Column(name = "strengths_json", columnDefinition = "TEXT")
    private String strengthsJson;

    @Column(name = "improvements_json", columnDefinition = "TEXT")
    private String improvementsJson;

    @Column(name = "recommended_topics_json", columnDefinition = "TEXT")
    private String recommendedTopicsJson;

    /**
     * True when any answer still needs a human. The report says so rather than
     * presenting a partial machine score as final.
     */
    @Column(name = "requires_human_review", nullable = false)
    private boolean requiresHumanReview = false;

    @Column(name = "computed_at", nullable = false)
    private Instant computedAt = Instant.now();

    @OneToMany(
            mappedBy = "result",
            cascade = CascadeType.ALL,
            orphanRemoval = true,
            fetch = FetchType.LAZY)
    private List<SkillScore> skillScores = new ArrayList<>();

    @OneToMany(
            mappedBy = "result",
            cascade = CascadeType.ALL,
            orphanRemoval = true,
            fetch = FetchType.LAZY)
    private List<TopicScore> topicScores = new ArrayList<>();

    @OneToMany(
            mappedBy = "result",
            cascade = CascadeType.ALL,
            orphanRemoval = true,
            fetch = FetchType.LAZY)
    private List<DifficultyScore> difficultyScores = new ArrayList<>();

    protected AssessmentResult() {
        // for JPA
    }

    public AssessmentResult(AssessmentSession session) {
        this.session = session;
    }

    /** Drops every breakdown row so a recomputation starts from a clean slate. */
    public void clearBreakdowns() {
        skillScores.clear();
        topicScores.clear();
        difficultyScores.clear();
    }

    public void addSkillScore(SkillScore score) {
        score.setResult(this);
        skillScores.add(score);
    }

    public void addTopicScore(TopicScore score) {
        score.setResult(this);
        topicScores.add(score);
    }

    public void addDifficultyScore(DifficultyScore score) {
        score.setResult(this);
        difficultyScores.add(score);
    }

    public UUID getId() {
        return id;
    }

    public AssessmentSession getSession() {
        return session;
    }

    public BigDecimal getOverallScore() {
        return overallScore;
    }

    public void setOverallScore(BigDecimal overallScore) {
        this.overallScore = overallScore;
    }

    public BigDecimal getOverallPercentage() {
        return overallPercentage;
    }

    public void setOverallPercentage(BigDecimal overallPercentage) {
        this.overallPercentage = overallPercentage;
    }

    public BigDecimal getObjectiveScore() {
        return objectiveScore;
    }

    public void setObjectiveScore(BigDecimal objectiveScore) {
        this.objectiveScore = objectiveScore;
    }

    public BigDecimal getObjectiveMax() {
        return objectiveMax;
    }

    public void setObjectiveMax(BigDecimal objectiveMax) {
        this.objectiveMax = objectiveMax;
    }

    public BigDecimal getCodingScore() {
        return codingScore;
    }

    public void setCodingScore(BigDecimal codingScore) {
        this.codingScore = codingScore;
    }

    public BigDecimal getCodingMax() {
        return codingMax;
    }

    public void setCodingMax(BigDecimal codingMax) {
        this.codingMax = codingMax;
    }

    public BigDecimal getBehavioralScore() {
        return behavioralScore;
    }

    public void setBehavioralScore(BigDecimal behavioralScore) {
        this.behavioralScore = behavioralScore;
    }

    public BigDecimal getBehavioralMax() {
        return behavioralMax;
    }

    public void setBehavioralMax(BigDecimal behavioralMax) {
        this.behavioralMax = behavioralMax;
    }

    public BigDecimal getCodingTestPassRate() {
        return codingTestPassRate;
    }

    public void setCodingTestPassRate(BigDecimal codingTestPassRate) {
        this.codingTestPassRate = codingTestPassRate;
    }

    public ReadinessLevel getReadinessLevel() {
        return readinessLevel;
    }

    public void setReadinessLevel(ReadinessLevel readinessLevel) {
        this.readinessLevel = readinessLevel;
    }

    public int getTotalTimeSeconds() {
        return totalTimeSeconds;
    }

    public void setTotalTimeSeconds(int totalTimeSeconds) {
        this.totalTimeSeconds = totalTimeSeconds;
    }

    public int getQuestionsAttempted() {
        return questionsAttempted;
    }

    public void setQuestionsAttempted(int questionsAttempted) {
        this.questionsAttempted = questionsAttempted;
    }

    public int getQuestionsTotal() {
        return questionsTotal;
    }

    public void setQuestionsTotal(int questionsTotal) {
        this.questionsTotal = questionsTotal;
    }

    public String getWeightsAppliedJson() {
        return weightsAppliedJson;
    }

    public void setWeightsAppliedJson(String weightsAppliedJson) {
        this.weightsAppliedJson = weightsAppliedJson;
    }

    public String getCalculationBreakdownJson() {
        return calculationBreakdownJson;
    }

    public void setCalculationBreakdownJson(String calculationBreakdownJson) {
        this.calculationBreakdownJson = calculationBreakdownJson;
    }

    public String getStrengthsJson() {
        return strengthsJson;
    }

    public void setStrengthsJson(String strengthsJson) {
        this.strengthsJson = strengthsJson;
    }

    public String getImprovementsJson() {
        return improvementsJson;
    }

    public void setImprovementsJson(String improvementsJson) {
        this.improvementsJson = improvementsJson;
    }

    public String getRecommendedTopicsJson() {
        return recommendedTopicsJson;
    }

    public void setRecommendedTopicsJson(String recommendedTopicsJson) {
        this.recommendedTopicsJson = recommendedTopicsJson;
    }

    public boolean isRequiresHumanReview() {
        return requiresHumanReview;
    }

    public void setRequiresHumanReview(boolean requiresHumanReview) {
        this.requiresHumanReview = requiresHumanReview;
    }

    public Instant getComputedAt() {
        return computedAt;
    }

    public void setComputedAt(Instant computedAt) {
        this.computedAt = computedAt;
    }

    public List<SkillScore> getSkillScores() {
        return skillScores;
    }

    public List<TopicScore> getTopicScores() {
        return topicScores;
    }

    public List<DifficultyScore> getDifficultyScores() {
        return difficultyScores;
    }
}
