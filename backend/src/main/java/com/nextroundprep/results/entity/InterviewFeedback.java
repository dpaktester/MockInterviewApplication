package com.nextroundprep.results.entity;

import com.nextroundprep.assessment.entity.AssessmentSession;
import com.nextroundprep.common.domain.BaseEntity;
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
 * A recruiter's structured write-up of an interview.
 *
 * <p>Confidential: visible to the authoring recruiter and to administrators,
 * never to the candidate. No candidate-facing DTO maps this entity.
 */
@Entity
@Table(name = "interview_feedback")
public class InterviewFeedback extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "session_id", nullable = false)
    private AssessmentSession session;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "recruiter_user_id", nullable = false)
    private User recruiter;

    @Enumerated(EnumType.STRING)
    @Column(name = "overall_recommendation", nullable = false, length = 30)
    private Recommendation overallRecommendation = Recommendation.NEUTRAL;

    @Column(name = "strengths", columnDefinition = "TEXT")
    private String strengths;

    @Column(name = "concerns", columnDefinition = "TEXT")
    private String concerns;

    @Column(name = "notes", columnDefinition = "TEXT")
    private String notes;

    @Column(name = "competency_ratings_json", columnDefinition = "TEXT")
    private String competencyRatingsJson;

    protected InterviewFeedback() {
        // for JPA
    }

    public InterviewFeedback(
            AssessmentSession session, User recruiter, Recommendation recommendation) {
        this.session = session;
        this.recruiter = recruiter;
        this.overallRecommendation = recommendation;
    }

    public AssessmentSession getSession() {
        return session;
    }

    public User getRecruiter() {
        return recruiter;
    }

    public Recommendation getOverallRecommendation() {
        return overallRecommendation;
    }

    public void setOverallRecommendation(Recommendation overallRecommendation) {
        this.overallRecommendation = overallRecommendation;
    }

    public String getStrengths() {
        return strengths;
    }

    public void setStrengths(String strengths) {
        this.strengths = strengths;
    }

    public String getConcerns() {
        return concerns;
    }

    public void setConcerns(String concerns) {
        this.concerns = concerns;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }

    public String getCompetencyRatingsJson() {
        return competencyRatingsJson;
    }

    public void setCompetencyRatingsJson(String competencyRatingsJson) {
        this.competencyRatingsJson = competencyRatingsJson;
    }
}
