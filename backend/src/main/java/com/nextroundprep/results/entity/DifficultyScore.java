package com.nextroundprep.results.entity;

import com.nextroundprep.question.entity.Difficulty;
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
import java.util.UUID;

/** Per-difficulty performance, so "fine on easy, lost on hard" is visible. */
@Entity
@Table(name = "difficulty_scores")
public class DifficultyScore extends AbstractBreakdownScore {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "result_id", nullable = false)
    private AssessmentResult result;

    @Enumerated(EnumType.STRING)
    @Column(name = "difficulty", nullable = false, length = 20)
    private Difficulty difficulty;

    protected DifficultyScore() {
        // for JPA
    }

    public DifficultyScore(Difficulty difficulty) {
        this.difficulty = difficulty;
    }

    public UUID getId() {
        return id;
    }

    public AssessmentResult getResult() {
        return result;
    }

    public void setResult(AssessmentResult result) {
        this.result = result;
    }

    public Difficulty getDifficulty() {
        return difficulty;
    }
}
