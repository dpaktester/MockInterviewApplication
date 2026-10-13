package com.nextroundprep.results.entity;

import com.nextroundprep.assessment.entity.AssessmentSession;
import com.nextroundprep.common.domain.CreationTimestampedEntity;
import com.nextroundprep.user.entity.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/** The candidate's own note on a session: how it felt, what to revisit. */
@Entity
@Table(name = "candidate_feedback")
public class CandidateFeedback extends CreationTimestampedEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "session_id", nullable = false)
    private AssessmentSession session;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "author_user_id", nullable = false)
    private User author;

    @Column(name = "content", nullable = false, columnDefinition = "TEXT")
    private String content;

    @Column(name = "rating")
    private Integer rating;

    protected CandidateFeedback() {
        // for JPA
    }

    public CandidateFeedback(AssessmentSession session, User author, String content) {
        this.session = session;
        this.author = author;
        this.content = content;
    }

    public AssessmentSession getSession() {
        return session;
    }

    public User getAuthor() {
        return author;
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }

    public Integer getRating() {
        return rating;
    }

    public void setRating(Integer rating) {
        this.rating = rating;
    }
}
