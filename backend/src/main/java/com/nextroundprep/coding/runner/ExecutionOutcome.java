package com.nextroundprep.coding.runner;

import com.nextroundprep.coding.entity.ExecutionStatus;

/**
 * What the runner reported for one execution.
 *
 * <p>{@code status} here describes how the <em>program</em> behaved, not
 * whether the output was correct: deciding pass/fail is the comparator's job,
 * so a provider adapter never needs to know the expected output.
 */
public record ExecutionOutcome(
        ExecutionStatus status,
        String stdout,
        String stderr,
        String compileOutput,
        Integer exitCode,
        Integer executionTimeMs,
        Integer memoryKb,
        String detail) {

    /** The program ran and produced output; correctness is decided elsewhere. */
    public boolean ran() {
        return status == ExecutionStatus.PASSED || status == ExecutionStatus.FAILED;
    }

    public static ExecutionOutcome ok(
            String stdout,
            String stderr,
            Integer exitCode,
            Integer executionTimeMs,
            Integer memoryKb) {
        return new ExecutionOutcome(
                ExecutionStatus.FAILED,
                stdout,
                stderr,
                null,
                exitCode,
                executionTimeMs,
                memoryKb,
                null);
    }

    public static ExecutionOutcome compileError(String compileOutput) {
        return new ExecutionOutcome(
                ExecutionStatus.COMPILE_ERROR,
                null,
                null,
                compileOutput,
                null,
                null,
                null,
                "Compilation failed");
    }

    public static ExecutionOutcome of(ExecutionStatus status, String detail) {
        return new ExecutionOutcome(status, null, null, null, null, null, null, detail);
    }
}
