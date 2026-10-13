package com.nextroundprep.results.entity;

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

/**
 * Per-topic accuracy within one result.
 *
 * <p>The topic is stored as free text, not a foreign key: it is a snapshot of
 * what the question said at the time, so renaming a topic later must not
 * rewrite history.
 */
@Entity
@Table(name = "topic_scores")
public class TopicScore extends AbstractBreakdownScore {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "result_id", nullable = false)
    private AssessmentResult result;

    @Column(name = "topic", nullable = false, length = 150)
    private String topic;

    protected TopicScore() {
        // for JPA
    }

    public TopicScore(String topic) {
        this.topic = topic;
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

    public String getTopic() {
        return topic;
    }
}
