package com.nextroundprep.question.entity;

import com.nextroundprep.common.domain.CreationTimestampedEntity;
import com.nextroundprep.user.entity.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/**
 * One entry in a question's approval audit trail.
 *
 * <p>Append-only: a rejection followed by an approval leaves both rows, so
 * "who let this question through" always has an answer.
 */
@Entity
@Table(name = "question_review_records")
public class QuestionReviewRecord extends CreationTimestampedEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "question_id", nullable = false)
    private Question question;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reviewer_user_id")
    private User reviewer;

    @Enumerated(EnumType.STRING)
    @Column(name = "action", nullable = false, length = 30)
    private ReviewAction action;

    @Enumerated(EnumType.STRING)
    @Column(name = "previous_status", nullable = false, length = 30)
    private ReviewStatus previousStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "new_status", nullable = false, length = 30)
    private ReviewStatus newStatus;

    @Column(name = "comments", length = 2000)
    private String comments;

    protected QuestionReviewRecord() {
        // for JPA
    }

    public QuestionReviewRecord(
            Question question,
            User reviewer,
            ReviewAction action,
            ReviewStatus previousStatus,
            ReviewStatus newStatus) {
        this.question = question;
        this.reviewer = reviewer;
        this.action = action;
        this.previousStatus = previousStatus;
        this.newStatus = newStatus;
    }

    public Question getQuestion() {
        return question;
    }

    public User getReviewer() {
        return reviewer;
    }

    public ReviewAction getAction() {
        return action;
    }

    public ReviewStatus getPreviousStatus() {
        return previousStatus;
    }

    public ReviewStatus getNewStatus() {
        return newStatus;
    }

    public String getComments() {
        return comments;
    }

    public void setComments(String comments) {
        this.comments = comments;
    }
}
