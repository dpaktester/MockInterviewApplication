package com.nextroundprep.question.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.util.UUID;

/** Knowledge a candidate is assumed to already have before attempting this question. */
@Entity
@Table(name = "question_prerequisites")
public class QuestionPrerequisite {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "question_id", nullable = false)
    private Question question;

    @Column(name = "prerequisite", nullable = false, length = 150)
    private String prerequisite;

    protected QuestionPrerequisite() {
        // for JPA
    }

    public QuestionPrerequisite(Question question, String prerequisite) {
        this.question = question;
        this.prerequisite = prerequisite;
    }

    public UUID getId() {
        return id;
    }

    public Question getQuestion() {
        return question;
    }

    public String getPrerequisite() {
        return prerequisite;
    }
}
