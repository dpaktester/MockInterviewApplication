package com.nextroundprep.assessment.entity;

import com.nextroundprep.common.domain.BaseEntity;
import com.nextroundprep.question.entity.QuestionOption;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * The candidate's answer to one served question.
 *
 * <p>There is exactly one row per served question, upserted on every autosave,
 * so resuming an interview is simply reading these rows back. Scoring fields
 * are filled in by the server after submission and are never accepted from the
 * client.
 */
@Entity
@Table(name = "candidate_answers")
public class CandidateAnswer extends BaseEntity {

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "assessment_question_id", nullable = false, unique = true)
    private AssessmentQuestion assessmentQuestion;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "session_id", nullable = false)
    private AssessmentSession session;

    @Column(name = "answer_text", columnDefinition = "TEXT")
    private String answerText;

    @Column(name = "boolean_answer")
    private Boolean booleanAnswer;

    @Column(name = "is_correct")
    private Boolean correct;

    @Column(name = "awarded_score", precision = 6, scale = 2)
    private BigDecimal awardedScore;

    @Column(name = "max_score", nullable = false, precision = 6, scale = 2)
    private BigDecimal maxScore = BigDecimal.ONE;

    @Column(name = "auto_scored", nullable = false)
    private boolean autoScored = false;

    @Enumerated(EnumType.STRING)
    @Column(name = "evaluation_source", nullable = false, length = 30)
    private EvaluationSource evaluationSource = EvaluationSource.NONE;

    @Column(name = "evaluator_notes", columnDefinition = "TEXT")
    private String evaluatorNotes;

    @Column(name = "requires_human_review", nullable = false)
    private boolean requiresHumanReview = false;

    @Column(name = "time_spent_seconds", nullable = false)
    private int timeSpentSeconds = 0;

    @Column(name = "answered_at")
    private Instant answeredAt;

    @OneToMany(
            mappedBy = "answer",
            cascade = CascadeType.ALL,
            orphanRemoval = true,
            fetch = FetchType.EAGER)
    private Set<CandidateAnswerOption> selectedOptions = new LinkedHashSet<>();

    protected CandidateAnswer() {
        // for JPA
    }

    public CandidateAnswer(AssessmentQuestion assessmentQuestion) {
        this.assessmentQuestion = assessmentQuestion;
        this.session = assessmentQuestion.getSession();
        this.maxScore = assessmentQuestion.getMaxScore();
    }

    /** Replaces the selected options wholesale, which is what an autosave means. */
    public void replaceSelectedOptions(List<QuestionOption> options) {
        selectedOptions.clear();
        for (QuestionOption option : options) {
            selectedOptions.add(new CandidateAnswerOption(this, option));
        }
    }

    public List<UUID> selectedOptionIds() {
        List<UUID> ids = new ArrayList<>();
        for (CandidateAnswerOption option : selectedOptions) {
            ids.add(option.getOption().getId());
        }
        return ids;
    }

    /** True when the candidate has supplied anything at all. */
    public boolean isAttempted() {
        return (answerText != null && !answerText.isBlank())
                || booleanAnswer != null
                || !selectedOptions.isEmpty();
    }

    public AssessmentQuestion getAssessmentQuestion() {
        return assessmentQuestion;
    }

    public AssessmentSession getSession() {
        return session;
    }

    public String getAnswerText() {
        return answerText;
    }

    public void setAnswerText(String answerText) {
        this.answerText = answerText;
    }

    public Boolean getBooleanAnswer() {
        return booleanAnswer;
    }

    public void setBooleanAnswer(Boolean booleanAnswer) {
        this.booleanAnswer = booleanAnswer;
    }

    public Boolean getCorrect() {
        return correct;
    }

    public void setCorrect(Boolean correct) {
        this.correct = correct;
    }

    public BigDecimal getAwardedScore() {
        return awardedScore;
    }

    public void setAwardedScore(BigDecimal awardedScore) {
        this.awardedScore = awardedScore;
    }

    public BigDecimal getMaxScore() {
        return maxScore;
    }

    public void setMaxScore(BigDecimal maxScore) {
        this.maxScore = maxScore;
    }

    public boolean isAutoScored() {
        return autoScored;
    }

    public void setAutoScored(boolean autoScored) {
        this.autoScored = autoScored;
    }

    public EvaluationSource getEvaluationSource() {
        return evaluationSource;
    }

    public void setEvaluationSource(EvaluationSource evaluationSource) {
        this.evaluationSource = evaluationSource;
    }

    public String getEvaluatorNotes() {
        return evaluatorNotes;
    }

    public void setEvaluatorNotes(String evaluatorNotes) {
        this.evaluatorNotes = evaluatorNotes;
    }

    public boolean isRequiresHumanReview() {
        return requiresHumanReview;
    }

    public void setRequiresHumanReview(boolean requiresHumanReview) {
        this.requiresHumanReview = requiresHumanReview;
    }

    public int getTimeSpentSeconds() {
        return timeSpentSeconds;
    }

    public void setTimeSpentSeconds(int timeSpentSeconds) {
        this.timeSpentSeconds = timeSpentSeconds;
    }

    public Instant getAnsweredAt() {
        return answeredAt;
    }

    public void setAnsweredAt(Instant answeredAt) {
        this.answeredAt = answeredAt;
    }

    public Set<CandidateAnswerOption> getSelectedOptions() {
        return selectedOptions;
    }
}
