package com.nextroundprep.results.entity;

import com.nextroundprep.assessment.entity.CandidateAnswer;
import com.nextroundprep.common.domain.CreationTimestampedEntity;
import com.nextroundprep.user.entity.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;

/**
 * One rubric's mark against one behavioral answer.
 *
 * <p>Every score carries {@code evidence} — the candidate's own words that
 * justified it — and a {@code rationale}. A score with neither is not
 * defensible feedback, so the service refuses to store one.
 *
 * <p>An automated score is <b>advisory</b>: {@code aiAssisted} stays true and
 * the answer keeps {@code requiresHumanReview} until a reviewer confirms it
 * through {@link #reviewedBy(User)}.
 */
@Entity
@Table(name = "behavioral_rubric_scores")
public class BehavioralRubricScore extends CreationTimestampedEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "candidate_answer_id", nullable = false)
    private CandidateAnswer candidateAnswer;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "rubric_id", nullable = false)
    private BehavioralRubric rubric;

    @Column(name = "score", nullable = false, precision = 6, scale = 2)
    private BigDecimal score = BigDecimal.ZERO;

    @Column(name = "max_score", nullable = false, precision = 6, scale = 2)
    private BigDecimal maxScore = new BigDecimal("5.00");

    @Column(name = "evidence", columnDefinition = "TEXT")
    private String evidence;

    @Column(name = "rationale", columnDefinition = "TEXT")
    private String rationale;

    @Column(name = "ai_assisted", nullable = false)
    private boolean aiAssisted = false;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reviewed_by_user_id")
    private User reviewedBy;

    @Column(name = "reviewed_at")
    private Instant reviewedAt;

    protected BehavioralRubricScore() {
        // for JPA
    }

    public BehavioralRubricScore(
            CandidateAnswer candidateAnswer, BehavioralRubric rubric, BigDecimal score) {
        this.candidateAnswer = candidateAnswer;
        this.rubric = rubric;
        this.maxScore = rubric.getMaxScore();
        this.score = score;
    }

    /** Records human confirmation, which supersedes any advisory score. */
    public void reviewedBy(User reviewer) {
        this.reviewedBy = reviewer;
        this.reviewedAt = Instant.now();
        this.aiAssisted = false;
    }

    /** This rubric's mark as a 0..1 fraction, for weighting into a section score. */
    public BigDecimal fraction() {
        if (maxScore == null || maxScore.signum() <= 0) {
            return BigDecimal.ZERO;
        }
        return score.divide(maxScore, 6, RoundingMode.HALF_UP);
    }

    public CandidateAnswer getCandidateAnswer() {
        return candidateAnswer;
    }

    public BehavioralRubric getRubric() {
        return rubric;
    }

    public BigDecimal getScore() {
        return score;
    }

    public void setScore(BigDecimal score) {
        this.score = score;
    }

    public BigDecimal getMaxScore() {
        return maxScore;
    }

    public void setMaxScore(BigDecimal maxScore) {
        this.maxScore = maxScore;
    }

    public String getEvidence() {
        return evidence;
    }

    public void setEvidence(String evidence) {
        this.evidence = evidence;
    }

    public String getRationale() {
        return rationale;
    }

    public void setRationale(String rationale) {
        this.rationale = rationale;
    }

    public boolean isAiAssisted() {
        return aiAssisted;
    }

    public void setAiAssisted(boolean aiAssisted) {
        this.aiAssisted = aiAssisted;
    }

    public User getReviewedBy() {
        return reviewedBy;
    }

    public Instant getReviewedAt() {
        return reviewedAt;
    }
}
