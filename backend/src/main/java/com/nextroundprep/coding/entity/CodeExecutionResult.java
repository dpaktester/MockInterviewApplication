package com.nextroundprep.coding.entity;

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
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * The outcome of running one test case.
 *
 * <p>{@link #visibility} mirrors the test case so the candidate projection can
 * drop HIDDEN rows at the SQL level rather than relying on a DTO mapper.
 */
@Entity
@Table(name = "code_execution_results")
public class CodeExecutionResult {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "submission_id", nullable = false)
    private CodeSubmission submission;

    @Column(name = "test_case_id")
    private UUID testCaseId;

    @Column(name = "test_case_name", length = 150)
    private String testCaseName;

    @Enumerated(EnumType.STRING)
    @Column(name = "visibility", nullable = false, length = 10)
    private TestCaseVisibility visibility = TestCaseVisibility.HIDDEN;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    private ExecutionStatus status;

    @Column(name = "passed", nullable = false)
    private boolean passed = false;

    @Column(name = "exit_code")
    private Integer exitCode;

    @Column(name = "stdout", columnDefinition = "TEXT")
    private String stdout;

    @Column(name = "stderr", columnDefinition = "TEXT")
    private String stderr;

    @Column(name = "execution_time_ms")
    private Integer executionTimeMs;

    @Column(name = "memory_kb")
    private Integer memoryKb;

    @Column(name = "weight", nullable = false, precision = 5, scale = 2)
    private BigDecimal weight = BigDecimal.ONE;

    @Column(name = "display_order", nullable = false)
    private int displayOrder = 0;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    protected CodeExecutionResult() {
        // for JPA
    }

    public CodeExecutionResult(
            CodeSubmission submission,
            CodingTestCase testCase,
            ExecutionStatus status,
            boolean passed) {
        this.submission = submission;
        this.testCaseId = testCase.getId();
        this.testCaseName = testCase.getName();
        this.visibility = testCase.getVisibility();
        this.weight = testCase.getWeight();
        this.displayOrder = testCase.getDisplayOrder();
        this.status = status;
        this.passed = passed;
    }

    public boolean isHidden() {
        return visibility == TestCaseVisibility.HIDDEN;
    }

    public UUID getId() {
        return id;
    }

    public CodeSubmission getSubmission() {
        return submission;
    }

    public UUID getTestCaseId() {
        return testCaseId;
    }

    public String getTestCaseName() {
        return testCaseName;
    }

    public TestCaseVisibility getVisibility() {
        return visibility;
    }

    public ExecutionStatus getStatus() {
        return status;
    }

    public boolean isPassed() {
        return passed;
    }

    public Integer getExitCode() {
        return exitCode;
    }

    public void setExitCode(Integer exitCode) {
        this.exitCode = exitCode;
    }

    public String getStdout() {
        return stdout;
    }

    public void setStdout(String stdout) {
        this.stdout = stdout;
    }

    public String getStderr() {
        return stderr;
    }

    public void setStderr(String stderr) {
        this.stderr = stderr;
    }

    public Integer getExecutionTimeMs() {
        return executionTimeMs;
    }

    public void setExecutionTimeMs(Integer executionTimeMs) {
        this.executionTimeMs = executionTimeMs;
    }

    public Integer getMemoryKb() {
        return memoryKb;
    }

    public void setMemoryKb(Integer memoryKb) {
        this.memoryKb = memoryKb;
    }

    public BigDecimal getWeight() {
        return weight;
    }

    public int getDisplayOrder() {
        return displayOrder;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
