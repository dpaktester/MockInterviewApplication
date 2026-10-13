package com.nextroundprep.coding.entity;

import com.nextroundprep.assessment.entity.AssessmentQuestion;
import com.nextroundprep.assessment.entity.AssessmentSession;
import com.nextroundprep.user.entity.User;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * One press of Run or Submit in the online IDE.
 *
 * <p>Every dispatched attempt is persisted, including ones the runner could
 * not complete, so the submission history is a complete audit trail and a
 * candidate cannot lose work to a transient runner outage.
 */
@Entity
@Table(name = "code_submissions")
public class CodeSubmission {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "candidate_user_id", nullable = false)
    private User candidate;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "coding_challenge_id", nullable = false)
    private CodingChallenge challenge;

    /** Set when the submission was made inside an assessment. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "assessment_question_id")
    private AssessmentQuestion assessmentQuestion;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "session_id")
    private AssessmentSession session;

    @Enumerated(EnumType.STRING)
    @Column(name = "language", nullable = false, length = 30)
    private CodeLanguage language;

    @Column(name = "source_code", nullable = false, columnDefinition = "TEXT")
    private String sourceCode;

    @Column(name = "stdin", columnDefinition = "TEXT")
    private String stdin;

    @Enumerated(EnumType.STRING)
    @Column(name = "kind", nullable = false, length = 10)
    private SubmissionKind kind = SubmissionKind.RUN;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    private SubmissionStatus status = SubmissionStatus.QUEUED;

    /** Operator-safe explanation. Never contains stack traces or secrets. */
    @Column(name = "status_detail", length = 1000)
    private String statusDetail;

    @Column(name = "compile_output", columnDefinition = "TEXT")
    private String compileOutput;

    @Column(name = "total_tests", nullable = false)
    private int totalTests = 0;

    @Column(name = "passed_tests", nullable = false)
    private int passedTests = 0;

    @Column(name = "score", precision = 6, scale = 2)
    private BigDecimal score;

    @Column(name = "max_score", precision = 6, scale = 2)
    private BigDecimal maxScore;

    @Column(name = "total_time_ms")
    private Integer totalTimeMs;

    @Column(name = "max_memory_kb")
    private Integer maxMemoryKb;

    @Column(name = "runner_provider", length = 40)
    private String runnerProvider;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "completed_at")
    private Instant completedAt;

    @OneToMany(
            mappedBy = "submission",
            cascade = CascadeType.ALL,
            orphanRemoval = true,
            fetch = FetchType.LAZY)
    @OrderBy("displayOrder ASC")
    private List<CodeExecutionResult> results = new ArrayList<>();

    protected CodeSubmission() {
        // for JPA
    }

    public CodeSubmission(
            User candidate,
            CodingChallenge challenge,
            CodeLanguage language,
            String sourceCode,
            SubmissionKind kind) {
        this.candidate = candidate;
        this.challenge = challenge;
        this.language = language;
        this.sourceCode = sourceCode;
        this.kind = kind;
    }

    public void addResult(CodeExecutionResult result) {
        results.add(result);
    }

    /** Records a terminal state that produced no test results. */
    public void fail(SubmissionStatus status, String detail) {
        this.status = status;
        this.statusDetail = detail;
        this.completedAt = Instant.now();
    }

    /**
     * Recomputes the aggregate counters and the weighted score from the
     * per-test results. Only a {@link SubmissionKind#SUBMIT} is scored; a Run
     * is a convenience and never contributes to the assessment.
     */
    public void summarise(BigDecimal questionMaxScore) {
        this.totalTests = results.size();
        this.passedTests = (int) results.stream().filter(CodeExecutionResult::isPassed).count();
        this.totalTimeMs =
                results.stream()
                        .map(CodeExecutionResult::getExecutionTimeMs)
                        .filter(java.util.Objects::nonNull)
                        .mapToInt(Integer::intValue)
                        .sum();
        this.maxMemoryKb =
                results.stream()
                        .map(CodeExecutionResult::getMemoryKb)
                        .filter(java.util.Objects::nonNull)
                        .mapToInt(Integer::intValue)
                        .max()
                        .orElse(0);
        if (kind != SubmissionKind.SUBMIT || questionMaxScore == null) {
            return;
        }
        this.maxScore = questionMaxScore;
        this.score = questionMaxScore.multiply(passRate()).setScale(2, RoundingMode.HALF_UP);
    }

    /** Weighted fraction of test cases passed, in {@code [0, 1]}. */
    public BigDecimal passRate() {
        BigDecimal totalWeight =
                results.stream()
                        .map(CodeExecutionResult::getWeight)
                        .reduce(BigDecimal.ZERO, BigDecimal::add);
        if (totalWeight.signum() <= 0) {
            return BigDecimal.ZERO;
        }
        BigDecimal earned =
                results.stream()
                        .filter(CodeExecutionResult::isPassed)
                        .map(CodeExecutionResult::getWeight)
                        .reduce(BigDecimal.ZERO, BigDecimal::add);
        return earned.divide(totalWeight, 6, RoundingMode.HALF_UP);
    }

    public UUID getId() {
        return id;
    }

    public User getCandidate() {
        return candidate;
    }

    public CodingChallenge getChallenge() {
        return challenge;
    }

    public AssessmentQuestion getAssessmentQuestion() {
        return assessmentQuestion;
    }

    public void setAssessmentQuestion(AssessmentQuestion assessmentQuestion) {
        this.assessmentQuestion = assessmentQuestion;
    }

    public AssessmentSession getSession() {
        return session;
    }

    public void setSession(AssessmentSession session) {
        this.session = session;
    }

    public CodeLanguage getLanguage() {
        return language;
    }

    public String getSourceCode() {
        return sourceCode;
    }

    public String getStdin() {
        return stdin;
    }

    public void setStdin(String stdin) {
        this.stdin = stdin;
    }

    public SubmissionKind getKind() {
        return kind;
    }

    public SubmissionStatus getStatus() {
        return status;
    }

    public void setStatus(SubmissionStatus status) {
        this.status = status;
    }

    public String getStatusDetail() {
        return statusDetail;
    }

    public void setStatusDetail(String statusDetail) {
        this.statusDetail = statusDetail;
    }

    public String getCompileOutput() {
        return compileOutput;
    }

    public void setCompileOutput(String compileOutput) {
        this.compileOutput = compileOutput;
    }

    public int getTotalTests() {
        return totalTests;
    }

    public int getPassedTests() {
        return passedTests;
    }

    public BigDecimal getScore() {
        return score;
    }

    public BigDecimal getMaxScore() {
        return maxScore;
    }

    public Integer getTotalTimeMs() {
        return totalTimeMs;
    }

    public Integer getMaxMemoryKb() {
        return maxMemoryKb;
    }

    public String getRunnerProvider() {
        return runnerProvider;
    }

    public void setRunnerProvider(String runnerProvider) {
        this.runnerProvider = runnerProvider;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getCompletedAt() {
        return completedAt;
    }

    public void setCompletedAt(Instant completedAt) {
        this.completedAt = completedAt;
    }

    public List<CodeExecutionResult> getResults() {
        return results;
    }
}
