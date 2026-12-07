package com.nextroundprep.results.entity;

import com.nextroundprep.question.entity.Question;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.util.UUID;

/** Attaches a rubric to a behavioral question, with a per-question weight. */
@Entity
@Table(name = "question_behavioral_rubrics")
public class QuestionBehavioralRubric {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "question_id", nullable = false)
    private Question question;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "rubric_id", nullable = false)
    private BehavioralRubric rubric;

    @Column(name = "weight", nullable = false, precision = 5, scale = 2)
    private BigDecimal weight = BigDecimal.ONE;

    protected QuestionBehavioralRubric() {
        // for JPA
    }

    public QuestionBehavioralRubric(Question question, BehavioralRubric rubric, BigDecimal weight) {
        this.question = question;
        this.rubric = rubric;
        this.weight = weight == null ? BigDecimal.ONE : weight;
    }

    public UUID getId() {
        return id;
    }

    public Question getQuestion() {
        return question;
    }

    public BehavioralRubric getRubric() {
        return rubric;
    }

    public BigDecimal getWeight() {
        return weight;
    }

    public void setWeight(BigDecimal weight) {
        this.weight = weight;
    }
}
