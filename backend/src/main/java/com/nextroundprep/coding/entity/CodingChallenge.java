package com.nextroundprep.coding.entity;

import com.nextroundprep.question.entity.Question;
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
import jakarta.persistence.OneToMany;
import jakarta.persistence.OneToOne;
import jakarta.persistence.OrderBy;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * The coding-exercise half of a {@link Question} whose type is CODING.
 *
 * <p>Answer-key fields ({@link #expectedApproach}, {@link #evaluationRulesJson}
 * and the HIDDEN entries of {@link #testCases}) must never reach a candidate
 * DTO. The candidate projection is built in
 * {@code CodingService#toCandidateView}, which reads only PUBLIC test cases.
 */
@Entity
@Table(name = "coding_challenges")
public class CodingChallenge {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "question_id", nullable = false, unique = true)
    private Question question;

    @Column(name = "problem_statement", nullable = false, columnDefinition = "TEXT")
    private String problemStatement;

    @Column(name = "constraints_text", columnDefinition = "TEXT")
    private String constraintsText;

    @Column(name = "input_spec", columnDefinition = "TEXT")
    private String inputSpec;

    @Column(name = "output_spec", columnDefinition = "TEXT")
    private String outputSpec;

    @Column(name = "sample_io_json", columnDefinition = "TEXT")
    private String sampleIoJson;

    @Column(name = "time_limit_ms", nullable = false)
    private int timeLimitMs = 5000;

    @Column(name = "memory_limit_mb", nullable = false)
    private int memoryLimitMb = 256;

    /** Answer key. */
    @Column(name = "expected_approach", columnDefinition = "TEXT")
    private String expectedApproach;

    @Column(name = "complexity_expectation", length = 200)
    private String complexityExpectation;

    /** Answer key. */
    @Column(name = "evaluation_rules_json", columnDefinition = "TEXT")
    private String evaluationRulesJson;

    /** DDL + DML applied to a disposable scratch database for SQL challenges. */
    @Column(name = "sql_schema_setup", columnDefinition = "TEXT")
    private String sqlSchemaSetup;

    @Enumerated(EnumType.STRING)
    @Column(name = "challenge_kind", nullable = false, length = 30)
    private ChallengeKind challengeKind = ChallengeKind.ALGORITHM;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    @OneToMany(
            mappedBy = "challenge",
            cascade = CascadeType.ALL,
            orphanRemoval = true,
            fetch = FetchType.LAZY)
    @OrderBy("displayOrder ASC")
    private List<CodingChallengeLanguage> languages = new ArrayList<>();

    @OneToMany(
            mappedBy = "challenge",
            cascade = CascadeType.ALL,
            orphanRemoval = true,
            fetch = FetchType.LAZY)
    @OrderBy("displayOrder ASC")
    private List<CodingTestCase> testCases = new ArrayList<>();

    protected CodingChallenge() {
        // for JPA
    }

    public CodingChallenge(Question question, String problemStatement) {
        this.question = question;
        this.problemStatement = problemStatement;
    }

    @PreUpdate
    void touch() {
        this.updatedAt = Instant.now();
    }

    public void addLanguage(CodingChallengeLanguage language) {
        languages.add(language);
    }

    public void addTestCase(CodingTestCase testCase) {
        testCases.add(testCase);
    }

    /** Only the languages that are enabled on this challenge. */
    public List<CodeLanguage> enabledLanguages() {
        return languages.stream()
                .filter(CodingChallengeLanguage::isEnabled)
                .map(CodingChallengeLanguage::getLanguage)
                .toList();
    }

    public boolean supports(CodeLanguage language) {
        return enabledLanguages().contains(language);
    }

    public UUID getId() {
        return id;
    }

    public Question getQuestion() {
        return question;
    }

    public String getProblemStatement() {
        return problemStatement;
    }

    public void setProblemStatement(String problemStatement) {
        this.problemStatement = problemStatement;
    }

    public String getConstraintsText() {
        return constraintsText;
    }

    public void setConstraintsText(String constraintsText) {
        this.constraintsText = constraintsText;
    }

    public String getInputSpec() {
        return inputSpec;
    }

    public void setInputSpec(String inputSpec) {
        this.inputSpec = inputSpec;
    }

    public String getOutputSpec() {
        return outputSpec;
    }

    public void setOutputSpec(String outputSpec) {
        this.outputSpec = outputSpec;
    }

    public String getSampleIoJson() {
        return sampleIoJson;
    }

    public void setSampleIoJson(String sampleIoJson) {
        this.sampleIoJson = sampleIoJson;
    }

    public int getTimeLimitMs() {
        return timeLimitMs;
    }

    public void setTimeLimitMs(int timeLimitMs) {
        this.timeLimitMs = timeLimitMs;
    }

    public int getMemoryLimitMb() {
        return memoryLimitMb;
    }

    public void setMemoryLimitMb(int memoryLimitMb) {
        this.memoryLimitMb = memoryLimitMb;
    }

    public String getExpectedApproach() {
        return expectedApproach;
    }

    public void setExpectedApproach(String expectedApproach) {
        this.expectedApproach = expectedApproach;
    }

    public String getComplexityExpectation() {
        return complexityExpectation;
    }

    public void setComplexityExpectation(String complexityExpectation) {
        this.complexityExpectation = complexityExpectation;
    }

    public String getEvaluationRulesJson() {
        return evaluationRulesJson;
    }

    public void setEvaluationRulesJson(String evaluationRulesJson) {
        this.evaluationRulesJson = evaluationRulesJson;
    }

    public String getSqlSchemaSetup() {
        return sqlSchemaSetup;
    }

    public void setSqlSchemaSetup(String sqlSchemaSetup) {
        this.sqlSchemaSetup = sqlSchemaSetup;
    }

    public ChallengeKind getChallengeKind() {
        return challengeKind;
    }

    public void setChallengeKind(ChallengeKind challengeKind) {
        this.challengeKind = challengeKind;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public List<CodingChallengeLanguage> getLanguages() {
        return languages;
    }

    public List<CodingTestCase> getTestCases() {
        return testCases;
    }
}
