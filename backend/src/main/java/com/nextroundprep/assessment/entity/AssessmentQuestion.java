package com.nextroundprep.assessment.entity;

import com.nextroundprep.question.entity.Difficulty;
import com.nextroundprep.question.entity.Question;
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
import java.time.Instant;
import java.util.UUID;

/**
 * A question as served into one session.
 *
 * <p>The maximum score is copied here at serve time rather than read from the
 * question each time it is needed. A later edit to the bank must not be able
 * to change what a completed interview was marked out of.
 */
@Entity
@Table(name = "assessment_questions")
public class AssessmentQuestion {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "session_id", nullable = false)
    private AssessmentSession session;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "session_section_id", nullable = false)
    private AssessmentSessionSection section;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "question_id", nullable = false)
    private Question question;

    @Column(name = "display_order", nullable = false)
    private int displayOrder = 0;

    @Enumerated(EnumType.STRING)
    @Column(name = "assigned_difficulty", nullable = false, length = 20)
    private Difficulty assignedDifficulty = Difficulty.MEDIUM;

    @Column(name = "max_score", nullable = false, precision = 6, scale = 2)
    private BigDecimal maxScore = BigDecimal.ONE;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private AssessmentQuestionStatus status = AssessmentQuestionStatus.PENDING;

    @Column(name = "served_at")
    private Instant servedAt;

    protected AssessmentQuestion() {
        // for JPA
    }

    public AssessmentQuestion(
            AssessmentSession session,
            AssessmentSessionSection section,
            Question question,
            int displayOrder) {
        this.session = session;
        this.section = section;
        this.question = question;
        this.displayOrder = displayOrder;
        this.assignedDifficulty = question.getDifficulty();
        this.maxScore = question.getMaxScore();
    }

    public UUID getId() {
        return id;
    }

    public AssessmentSession getSession() {
        return session;
    }

    public AssessmentSessionSection getSection() {
        return section;
    }

    public Question getQuestion() {
        return question;
    }

    public int getDisplayOrder() {
        return displayOrder;
    }

    public void setDisplayOrder(int displayOrder) {
        this.displayOrder = displayOrder;
    }

    public Difficulty getAssignedDifficulty() {
        return assignedDifficulty;
    }

    public void setAssignedDifficulty(Difficulty assignedDifficulty) {
        this.assignedDifficulty = assignedDifficulty;
    }

    public BigDecimal getMaxScore() {
        return maxScore;
    }

    public void setMaxScore(BigDecimal maxScore) {
        this.maxScore = maxScore;
    }

    public AssessmentQuestionStatus getStatus() {
        return status;
    }

    public void setStatus(AssessmentQuestionStatus status) {
        this.status = status;
    }

    public Instant getServedAt() {
        return servedAt;
    }

    public void setServedAt(Instant servedAt) {
        this.servedAt = servedAt;
    }
}
