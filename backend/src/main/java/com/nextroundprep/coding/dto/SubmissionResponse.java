package com.nextroundprep.coding.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * The candidate's view of one execution attempt.
 *
 * <p>{@link #results} contains PUBLIC cases only. Hidden cases are reported
 * as two integers, so a candidate learns how many they passed without
 * learning what the cases are — which is what makes partial credit
 * explainable without leaking the key.
 */
public record SubmissionResponse(
        UUID id,
        UUID challengeId,
        String kind,
        String language,
        String status,
        String statusDetail,
        String compileOutput,
        int totalTests,
        int passedTests,
        long hiddenTestCount,
        long hiddenTestsPassed,
        BigDecimal score,
        BigDecimal maxScore,
        Integer totalTimeMs,
        Integer maxMemoryKb,
        Instant createdAt,
        Instant completedAt,
        List<ExecutionResultResponse> results) {

    /** One PUBLIC test case result. */
    public record ExecutionResultResponse(
            String testCaseName,
            String status,
            boolean passed,
            String stdout,
            String stderr,
            Integer exitCode,
            Integer executionTimeMs,
            Integer memoryKb) {}
}
