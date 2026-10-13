package com.nextroundprep.assessment.entity;

import com.nextroundprep.candidate.entity.CandidateProfile;
import com.nextroundprep.catalog.entity.JobRole;
import com.nextroundprep.common.domain.BaseEntity;
import com.nextroundprep.user.entity.User;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * One mock interview run.
 *
 * <p>Carries a snapshot of everything scoring depends on — the candidate's
 * experience at the time, the three section weights — so that editing a
 * profile or a template later cannot silently rewrite a finished interview's
 * result.
 */
@Entity
@Table(name = "assessment_sessions")
public class AssessmentSession extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "candidate_user_id", nullable = false)
    private User candidate;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "template_id")
    private AssessmentTemplate template;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "job_role_id")
    private JobRole jobRole;

    @Column(name = "resume_id")
    private UUID resumeId;

    @Column(name = "job_description_id")
    private UUID jobDescriptionId;

    @Column(name = "organization_id")
    private UUID organizationId;

    @Column(name = "title", nullable = false, length = 250)
    private String title;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    private SessionStatus status = SessionStatus.CREATED;

    @Enumerated(EnumType.STRING)
    @Column(name = "mode", nullable = false, length = 20)
    private SessionMode mode = SessionMode.FULL_INTERVIEW;

    @Column(name = "adaptive", nullable = false)
    private boolean adaptive = false;

    @Column(name = "requested_duration_minutes", nullable = false)
    private int requestedDurationMinutes = 60;

    @Enumerated(EnumType.STRING)
    @Column(name = "difficulty_preference", nullable = false, length = 20)
    private DifficultyPreference difficultyPreference = DifficultyPreference.BALANCED;

    /** The candidate's total experience when the interview was generated. */
    @Column(name = "experience_months_snapshot", nullable = false)
    private int experienceMonthsSnapshot = 0;

    @Column(name = "objective_weight", nullable = false, precision = 5, scale = 2)
    private BigDecimal objectiveWeight = new BigDecimal("30.00");

    @Column(name = "coding_weight", nullable = false, precision = 5, scale = 2)
    private BigDecimal codingWeight = new BigDecimal("50.00");

    @Column(name = "behavioral_weight", nullable = false, precision = 5, scale = 2)
    private BigDecimal behavioralWeight = new BigDecimal("20.00");

    /** The wizard's own answers, kept verbatim so a run can be explained later. */
    @Column(name = "configuration_json", columnDefinition = "TEXT")
    private String configurationJson;

    @Column(name = "started_at")
    private Instant startedAt;

    @Column(name = "expires_at")
    private Instant expiresAt;

    @Column(name = "submitted_at")
    private Instant submittedAt;

    @Column(name = "completed_at")
    private Instant completedAt;

    @OneToMany(mappedBy = "session", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("displayOrder asc")
    private List<AssessmentSessionSection> sections = new ArrayList<>();

    @OneToMany(mappedBy = "session", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("displayOrder asc")
    private List<AssessmentQuestion> questions = new ArrayList<>();

    protected AssessmentSession() {
        // for JPA
    }

    public AssessmentSession(User candidate, String title) {
        this.candidate = candidate;
        this.title = title;
    }

    // --- behaviour --------------------------------------------------------

    /**
     * Starts the clock.
     *
     * <p>The deadline is stored rather than recomputed per request so a slow
     * network or a server restart cannot hand the candidate extra time, and so
     * the UI and the server agree on exactly one instant.
     */
    public void start(Instant now) {
        if (startedAt == null) {
            startedAt = now;
            expiresAt = now.plus(Duration.ofMinutes(requestedDurationMinutes));
        }
        if (status == SessionStatus.CREATED) {
            status = SessionStatus.IN_PROGRESS;
        }
    }

    /** Whether the allotted time has run out. Practice runs are never timed. */
    public boolean isExpired(Instant now) {
        return mode != SessionMode.PRACTICE && expiresAt != null && now.isAfter(expiresAt);
    }

    public long secondsRemaining(Instant now) {
        if (expiresAt == null) {
            return requestedDurationMinutes * 60L;
        }
        return Math.max(0, Duration.between(now, expiresAt).toSeconds());
    }

    public boolean isOwnedBy(UUID userId) {
        return candidate != null && candidate.getId().equals(userId);
    }

    public void addSection(AssessmentSessionSection section) {
        sections.add(section);
    }

    public void addQuestion(AssessmentQuestion question) {
        questions.add(question);
    }

    /** Captures the profile values scoring must not see change afterwards. */
    public void snapshotFrom(CandidateProfile profile) {
        if (profile != null) {
            experienceMonthsSnapshot = profile.getTotalExperienceMonths();
        }
    }

    public List<AssessmentQuestion> questionsInOrder() {
        List<AssessmentQuestion> ordered = new ArrayList<>(questions);
        ordered.sort(Comparator.comparingInt(AssessmentQuestion::getDisplayOrder));
        return ordered;
    }

    // --- accessors --------------------------------------------------------

    public User getCandidate() {
        return candidate;
    }

    public AssessmentTemplate getTemplate() {
        return template;
    }

    public void setTemplate(AssessmentTemplate template) {
        this.template = template;
    }

    public JobRole getJobRole() {
        return jobRole;
    }

    public void setJobRole(JobRole jobRole) {
        this.jobRole = jobRole;
    }

    public UUID getResumeId() {
        return resumeId;
    }

    public void setResumeId(UUID resumeId) {
        this.resumeId = resumeId;
    }

    public UUID getJobDescriptionId() {
        return jobDescriptionId;
    }

    public void setJobDescriptionId(UUID jobDescriptionId) {
        this.jobDescriptionId = jobDescriptionId;
    }

    public UUID getOrganizationId() {
        return organizationId;
    }

    public void setOrganizationId(UUID organizationId) {
        this.organizationId = organizationId;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public SessionStatus getStatus() {
        return status;
    }

    public void setStatus(SessionStatus status) {
        this.status = status;
    }

    public SessionMode getMode() {
        return mode;
    }

    public void setMode(SessionMode mode) {
        this.mode = mode;
    }

    public boolean isAdaptive() {
        return adaptive;
    }

    public void setAdaptive(boolean adaptive) {
        this.adaptive = adaptive;
    }

    public int getRequestedDurationMinutes() {
        return requestedDurationMinutes;
    }

    public void setRequestedDurationMinutes(int requestedDurationMinutes) {
        this.requestedDurationMinutes = requestedDurationMinutes;
    }

    public DifficultyPreference getDifficultyPreference() {
        return difficultyPreference;
    }

    public void setDifficultyPreference(DifficultyPreference difficultyPreference) {
        this.difficultyPreference = difficultyPreference;
    }

    public int getExperienceMonthsSnapshot() {
        return experienceMonthsSnapshot;
    }

    public void setExperienceMonthsSnapshot(int experienceMonthsSnapshot) {
        this.experienceMonthsSnapshot = experienceMonthsSnapshot;
    }

    public BigDecimal getObjectiveWeight() {
        return objectiveWeight;
    }

    public void setObjectiveWeight(BigDecimal objectiveWeight) {
        this.objectiveWeight = objectiveWeight;
    }

    public BigDecimal getCodingWeight() {
        return codingWeight;
    }

    public void setCodingWeight(BigDecimal codingWeight) {
        this.codingWeight = codingWeight;
    }

    public BigDecimal getBehavioralWeight() {
        return behavioralWeight;
    }

    public void setBehavioralWeight(BigDecimal behavioralWeight) {
        this.behavioralWeight = behavioralWeight;
    }

    public String getConfigurationJson() {
        return configurationJson;
    }

    public void setConfigurationJson(String configurationJson) {
        this.configurationJson = configurationJson;
    }

    public Instant getStartedAt() {
        return startedAt;
    }

    public void setStartedAt(Instant startedAt) {
        this.startedAt = startedAt;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public void setExpiresAt(Instant expiresAt) {
        this.expiresAt = expiresAt;
    }

    public Instant getSubmittedAt() {
        return submittedAt;
    }

    public void setSubmittedAt(Instant submittedAt) {
        this.submittedAt = submittedAt;
    }

    public Instant getCompletedAt() {
        return completedAt;
    }

    public void setCompletedAt(Instant completedAt) {
        this.completedAt = completedAt;
    }

    public List<AssessmentSessionSection> getSections() {
        return sections;
    }

    public List<AssessmentQuestion> getQuestions() {
        return questions;
    }
}
