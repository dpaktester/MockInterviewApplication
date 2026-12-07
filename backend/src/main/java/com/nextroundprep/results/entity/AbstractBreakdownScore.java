package com.nextroundprep.results.entity;

import jakarta.persistence.Column;
import jakarta.persistence.MappedSuperclass;
import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * The counters every breakdown row shares.
 *
 * <p>Both a score total and a correct/attempted count are kept because they
 * answer different questions: the score says how many marks were earned, the
 * counters say how many questions were seen. A single hard question worth ten
 * marks must not look like ten easy ones.
 */
@MappedSuperclass
public abstract class AbstractBreakdownScore {

    @Column(name = "score", nullable = false, precision = 8, scale = 3)
    private BigDecimal score = BigDecimal.ZERO;

    @Column(name = "max_score", nullable = false, precision = 8, scale = 3)
    private BigDecimal maxScore = BigDecimal.ZERO;

    @Column(name = "percentage", nullable = false, precision = 6, scale = 3)
    private BigDecimal percentage = BigDecimal.ZERO;

    @Column(name = "questions_attempted", nullable = false)
    private int questionsAttempted = 0;

    @Column(name = "questions_correct", nullable = false)
    private int questionsCorrect = 0;

    /** Adds one question's contribution and recomputes the percentage. */
    public void accumulate(BigDecimal awarded, BigDecimal max, boolean attempted, boolean correct) {
        this.score = this.score.add(awarded == null ? BigDecimal.ZERO : awarded);
        this.maxScore = this.maxScore.add(max == null ? BigDecimal.ZERO : max);
        if (attempted) {
            this.questionsAttempted++;
        }
        if (correct) {
            this.questionsCorrect++;
        }
        recalculate();
    }

    private void recalculate() {
        if (maxScore.signum() <= 0) {
            this.percentage = BigDecimal.ZERO;
            return;
        }
        // A negatively-marked section can go below zero; a report that shows
        // -14% is confusing, so the floor is applied here rather than in the UI.
        BigDecimal raw =
                score.max(BigDecimal.ZERO)
                        .multiply(new BigDecimal("100"))
                        .divide(maxScore, 3, RoundingMode.HALF_UP);
        this.percentage = raw.min(new BigDecimal("100"));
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

    public BigDecimal getPercentage() {
        return percentage;
    }

    public void setPercentage(BigDecimal percentage) {
        this.percentage = percentage;
    }

    public int getQuestionsAttempted() {
        return questionsAttempted;
    }

    public void setQuestionsAttempted(int questionsAttempted) {
        this.questionsAttempted = questionsAttempted;
    }

    public int getQuestionsCorrect() {
        return questionsCorrect;
    }

    public void setQuestionsCorrect(int questionsCorrect) {
        this.questionsCorrect = questionsCorrect;
    }
}
