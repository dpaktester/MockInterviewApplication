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
import java.util.UUID;

/**
 * One input/expected-output pair for a coding challenge.
 *
 * <p>A HIDDEN case is answer key. Nothing about it — name, stdin, expected
 * output, or the candidate program's stdout for it — is returned to the
 * candidate; only an aggregate pass count is.
 */
@Entity
@Table(name = "coding_test_cases")
public class CodingTestCase {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "coding_challenge_id", nullable = false)
    private CodingChallenge challenge;

    @Column(name = "name", nullable = false, length = 150)
    private String name;

    @Column(name = "stdin", columnDefinition = "TEXT")
    private String stdin;

    @Column(name = "expected_output", nullable = false, columnDefinition = "TEXT")
    private String expectedOutput;

    @Enumerated(EnumType.STRING)
    @Column(name = "visibility", nullable = false, length = 10)
    private TestCaseVisibility visibility = TestCaseVisibility.HIDDEN;

    @Column(name = "weight", nullable = false, precision = 5, scale = 2)
    private BigDecimal weight = BigDecimal.ONE;

    @Enumerated(EnumType.STRING)
    @Column(name = "comparison_mode", nullable = false, length = 20)
    private ComparisonMode comparisonMode = ComparisonMode.TRIMMED_EXACT;

    @Column(name = "display_order", nullable = false)
    private int displayOrder = 0;

    protected CodingTestCase() {
        // for JPA
    }

    public CodingTestCase(
            CodingChallenge challenge,
            String name,
            String stdin,
            String expectedOutput,
            TestCaseVisibility visibility) {
        this.challenge = challenge;
        this.name = name;
        this.stdin = stdin;
        this.expectedOutput = expectedOutput;
        this.visibility = visibility;
    }

    public boolean isPublicCase() {
        return visibility == TestCaseVisibility.PUBLIC;
    }

    public UUID getId() {
        return id;
    }

    public CodingChallenge getChallenge() {
        return challenge;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getStdin() {
        return stdin;
    }

    public void setStdin(String stdin) {
        this.stdin = stdin;
    }

    public String getExpectedOutput() {
        return expectedOutput;
    }

    public void setExpectedOutput(String expectedOutput) {
        this.expectedOutput = expectedOutput;
    }

    public TestCaseVisibility getVisibility() {
        return visibility;
    }

    public void setVisibility(TestCaseVisibility visibility) {
        this.visibility = visibility;
    }

    public BigDecimal getWeight() {
        return weight;
    }

    public void setWeight(BigDecimal weight) {
        this.weight = weight;
    }

    public ComparisonMode getComparisonMode() {
        return comparisonMode;
    }

    public void setComparisonMode(ComparisonMode comparisonMode) {
        this.comparisonMode = comparisonMode;
    }

    public int getDisplayOrder() {
        return displayOrder;
    }

    public void setDisplayOrder(int displayOrder) {
        this.displayOrder = displayOrder;
    }
}
