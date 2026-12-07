package com.nextroundprep.question.entity;

import com.nextroundprep.catalog.entity.JobFamily;
import com.nextroundprep.catalog.entity.Skill;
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
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * A single bank question.
 *
 * <p>Answer-key material — {@link #expectedAnswer}, {@link #rubricJson} and
 * each option's correctness flag — lives on this entity but must never reach
 * a candidate. Candidate-facing responses are built by a dedicated projection
 * rather than by mapping this class, so adding a field here cannot
 * accidentally leak it.
 */
@Entity
@Table(name = "questions")
public class Question extends BaseEntity {

    /** Short human-quotable identifier, e.g. {@code Q-7F3A21}. */
    @Column(name = "public_ref", nullable = false, length = 40, unique = true)
    private String publicRef;

    @Column(name = "question_text", nullable = false, columnDefinition = "TEXT")
    private String questionText;

    @Enumerated(EnumType.STRING)
    @Column(name = "question_type", nullable = false, length = 40)
    private QuestionType questionType;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "job_family_id")
    private JobFamily jobFamily;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "primary_skill_id", nullable = false)
    private Skill primarySkill;

    @Column(name = "topic", length = 150)
    private String topic;

    @Column(name = "subtopic", length = 150)
    private String subtopic;

    @Column(name = "min_experience_months", nullable = false)
    private int minExperienceMonths = 0;

    @Column(name = "max_experience_months")
    private Integer maxExperienceMonths;

    @Column(name = "seniority_band", length = 60)
    private String seniorityBand;

    @Enumerated(EnumType.STRING)
    @Column(name = "difficulty", nullable = false, length = 20)
    private Difficulty difficulty = Difficulty.MEDIUM;

    // --- answer key ------------------------------------------------------

    @Column(name = "expected_answer", columnDefinition = "TEXT")
    private String expectedAnswer;

    @Column(name = "rubric_json", columnDefinition = "TEXT")
    private String rubricJson;

    /**
     * Post-answer teaching text.
     *
     * <p>Not answer key in the same sense as the rubric — it is released to
     * the candidate once the question is submitted, never before.
     */
    @Column(name = "explanation", columnDefinition = "TEXT")
    private String explanation;

    // --- scoring ---------------------------------------------------------

    @Column(name = "max_score", nullable = false, precision = 6, scale = 2)
    private BigDecimal maxScore = BigDecimal.ONE;

    @Column(name = "weight", nullable = false, precision = 5, scale = 2)
    private BigDecimal weight = BigDecimal.ONE;

    @Column(name = "estimated_time_seconds", nullable = false)
    private int estimatedTimeSeconds = 90;

    // --- provenance and workflow -----------------------------------------

    @Column(name = "source", length = 200)
    private String source;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "author_user_id")
    private User author;

    @Enumerated(EnumType.STRING)
    @Column(name = "review_status", nullable = false, length = 30)
    private ReviewStatus reviewStatus = ReviewStatus.DRAFT;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "approved_by_user_id")
    private User approvedBy;

    @Column(name = "approved_at")
    private Instant approvedAt;

    @Column(name = "rejection_reason", length = 1000)
    private String rejectionReason;

    @Column(name = "version", nullable = false)
    private int version = 1;

    @Column(name = "active", nullable = false)
    private boolean active = true;

    @Column(name = "archived_at")
    private Instant archivedAt;

    // --- duplicate detection ---------------------------------------------

    @Column(name = "content_hash", nullable = false, length = 64)
    private String contentHash;

    @Column(name = "normalized_text", nullable = false, columnDefinition = "TEXT")
    private String normalizedText;

    @Column(name = "ai_generated", nullable = false)
    private boolean aiGenerated = false;

    @Column(name = "import_batch_id")
    private UUID importBatchId;

    @Column(name = "organization_id")
    private UUID organizationId;

    @Column(name = "created_by_user_id")
    private UUID createdByUserId;

    // --- children ---------------------------------------------------------

    @OneToMany(
            mappedBy = "question",
            cascade = CascadeType.ALL,
            orphanRemoval = true,
            fetch = FetchType.LAZY)
    @OrderBy("displayOrder asc")
    private List<QuestionOption> options = new ArrayList<>();

    @OneToMany(
            mappedBy = "question",
            cascade = CascadeType.ALL,
            orphanRemoval = true,
            fetch = FetchType.LAZY)
    private List<QuestionSkill> secondarySkills = new ArrayList<>();

    @OneToMany(
            mappedBy = "question",
            cascade = CascadeType.ALL,
            orphanRemoval = true,
            fetch = FetchType.LAZY)
    private List<QuestionTag> tags = new ArrayList<>();

    @OneToMany(
            mappedBy = "question",
            cascade = CascadeType.ALL,
            orphanRemoval = true,
            fetch = FetchType.LAZY)
    private List<QuestionPrerequisite> prerequisites = new ArrayList<>();

    protected Question() {
        // for JPA
    }

    public Question(String publicRef, String questionText, QuestionType questionType, Skill primarySkill) {
        this.publicRef = publicRef;
        this.questionText = questionText;
        this.questionType = questionType;
        this.primarySkill = primarySkill;
    }

    /** True when a candidate with {@code totalMonths} of experience is in scope. */
    public boolean appliesTo(int totalMonths) {
        if (totalMonths < minExperienceMonths) {
            return false;
        }
        return maxExperienceMonths == null || totalMonths < maxExperienceMonths;
    }

    /** True when the question may be served to a candidate right now. */
    public boolean isServable() {
        return active && archivedAt == null && reviewStatus.isUsable();
    }

    public void addOption(QuestionOption option) {
        options.add(option);
    }

    public void clearOptions() {
        options.clear();
    }

    public void addTag(String tag) {
        tags.add(new QuestionTag(this, tag));
    }

    public void clearTags() {
        tags.clear();
    }

    public void addPrerequisite(String prerequisite) {
        prerequisites.add(new QuestionPrerequisite(this, prerequisite));
    }

    public void clearPrerequisites() {
        prerequisites.clear();
    }

    public void addSecondarySkill(QuestionSkill skill) {
        secondarySkills.add(skill);
    }

    public void clearSecondarySkills() {
        secondarySkills.clear();
    }

    public String getPublicRef() {
        return publicRef;
    }

    public void setPublicRef(String publicRef) {
        this.publicRef = publicRef;
    }

    public String getQuestionText() {
        return questionText;
    }

    public void setQuestionText(String questionText) {
        this.questionText = questionText;
    }

    public QuestionType getQuestionType() {
        return questionType;
    }

    public void setQuestionType(QuestionType questionType) {
        this.questionType = questionType;
    }

    public JobFamily getJobFamily() {
        return jobFamily;
    }

    public void setJobFamily(JobFamily jobFamily) {
        this.jobFamily = jobFamily;
    }

    public Skill getPrimarySkill() {
        return primarySkill;
    }

    public void setPrimarySkill(Skill primarySkill) {
        this.primarySkill = primarySkill;
    }

    public String getTopic() {
        return topic;
    }

    public void setTopic(String topic) {
        this.topic = topic;
    }

    public String getSubtopic() {
        return subtopic;
    }

    public void setSubtopic(String subtopic) {
        this.subtopic = subtopic;
    }

    public int getMinExperienceMonths() {
        return minExperienceMonths;
    }

    public void setMinExperienceMonths(int minExperienceMonths) {
        this.minExperienceMonths = minExperienceMonths;
    }

    public Integer getMaxExperienceMonths() {
        return maxExperienceMonths;
    }

    public void setMaxExperienceMonths(Integer maxExperienceMonths) {
        this.maxExperienceMonths = maxExperienceMonths;
    }

    public String getSeniorityBand() {
        return seniorityBand;
    }

    public void setSeniorityBand(String seniorityBand) {
        this.seniorityBand = seniorityBand;
    }

    public Difficulty getDifficulty() {
        return difficulty;
    }

    public void setDifficulty(Difficulty difficulty) {
        this.difficulty = difficulty;
    }

    public String getExpectedAnswer() {
        return expectedAnswer;
    }

    public void setExpectedAnswer(String expectedAnswer) {
        this.expectedAnswer = expectedAnswer;
    }

    public String getRubricJson() {
        return rubricJson;
    }

    public void setRubricJson(String rubricJson) {
        this.rubricJson = rubricJson;
    }

    public String getExplanation() {
        return explanation;
    }

    public void setExplanation(String explanation) {
        this.explanation = explanation;
    }

    public BigDecimal getMaxScore() {
        return maxScore;
    }

    public void setMaxScore(BigDecimal maxScore) {
        this.maxScore = maxScore;
    }

    public BigDecimal getWeight() {
        return weight;
    }

    public void setWeight(BigDecimal weight) {
        this.weight = weight;
    }

    public int getEstimatedTimeSeconds() {
        return estimatedTimeSeconds;
    }

    public void setEstimatedTimeSeconds(int estimatedTimeSeconds) {
        this.estimatedTimeSeconds = estimatedTimeSeconds;
    }

    public String getSource() {
        return source;
    }

    public void setSource(String source) {
        this.source = source;
    }

    public User getAuthor() {
        return author;
    }

    public void setAuthor(User author) {
        this.author = author;
    }

    public ReviewStatus getReviewStatus() {
        return reviewStatus;
    }

    public void setReviewStatus(ReviewStatus reviewStatus) {
        this.reviewStatus = reviewStatus;
    }

    public User getApprovedBy() {
        return approvedBy;
    }

    public void setApprovedBy(User approvedBy) {
        this.approvedBy = approvedBy;
    }

    public Instant getApprovedAt() {
        return approvedAt;
    }

    public void setApprovedAt(Instant approvedAt) {
        this.approvedAt = approvedAt;
    }

    public String getRejectionReason() {
        return rejectionReason;
    }

    public void setRejectionReason(String rejectionReason) {
        this.rejectionReason = rejectionReason;
    }

    public int getVersion() {
        return version;
    }

    public void setVersion(int version) {
        this.version = version;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public Instant getArchivedAt() {
        return archivedAt;
    }

    public void setArchivedAt(Instant archivedAt) {
        this.archivedAt = archivedAt;
    }

    public String getContentHash() {
        return contentHash;
    }

    public void setContentHash(String contentHash) {
        this.contentHash = contentHash;
    }

    public String getNormalizedText() {
        return normalizedText;
    }

    public void setNormalizedText(String normalizedText) {
        this.normalizedText = normalizedText;
    }

    public boolean isAiGenerated() {
        return aiGenerated;
    }

    public void setAiGenerated(boolean aiGenerated) {
        this.aiGenerated = aiGenerated;
    }

    public UUID getImportBatchId() {
        return importBatchId;
    }

    public void setImportBatchId(UUID importBatchId) {
        this.importBatchId = importBatchId;
    }

    public UUID getOrganizationId() {
        return organizationId;
    }

    public void setOrganizationId(UUID organizationId) {
        this.organizationId = organizationId;
    }

    public UUID getCreatedByUserId() {
        return createdByUserId;
    }

    public void setCreatedByUserId(UUID createdByUserId) {
        this.createdByUserId = createdByUserId;
    }

    public List<QuestionOption> getOptions() {
        return options;
    }

    public List<QuestionSkill> getSecondarySkills() {
        return secondarySkills;
    }

    public List<QuestionTag> getTags() {
        return tags;
    }

    public List<QuestionPrerequisite> getPrerequisites() {
        return prerequisites;
    }
}
