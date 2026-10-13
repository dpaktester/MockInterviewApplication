package com.nextroundprep.assessment.entity;

import com.nextroundprep.question.entity.QuestionOption;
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

/** One option the candidate selected, for single- and multi-answer questions. */
@Entity
@Table(name = "candidate_answer_options")
public class CandidateAnswerOption {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "candidate_answer_id", nullable = false)
    private CandidateAnswer answer;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "question_option_id", nullable = false)
    private QuestionOption option;

    protected CandidateAnswerOption() {
        // for JPA
    }

    public CandidateAnswerOption(CandidateAnswer answer, QuestionOption option) {
        this.answer = answer;
        this.option = option;
    }

    public UUID getId() {
        return id;
    }

    public CandidateAnswer getAnswer() {
        return answer;
    }

    public QuestionOption getOption() {
        return option;
    }
}
