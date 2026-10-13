package com.nextroundprep.question.entity;

import com.nextroundprep.catalog.entity.Skill;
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

/**
 * A secondary skill the question also exercises.
 *
 * <p>Lets a "Spring Data JPA" question count partially towards SQL coverage
 * without being filed under SQL as its primary skill.
 */
@Entity
@Table(name = "question_skills")
public class QuestionSkill {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "question_id", nullable = false)
    private Question question;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "skill_id", nullable = false)
    private Skill skill;

    @Column(name = "weight", nullable = false, precision = 5, scale = 2)
    private BigDecimal weight = BigDecimal.ONE;

    protected QuestionSkill() {
        // for JPA
    }

    public QuestionSkill(Question question, Skill skill, BigDecimal weight) {
        this.question = question;
        this.skill = skill;
        this.weight = weight == null ? BigDecimal.ONE : weight;
    }

    public UUID getId() {
        return id;
    }

    public Question getQuestion() {
        return question;
    }

    public Skill getSkill() {
        return skill;
    }

    public BigDecimal getWeight() {
        return weight;
    }
}
