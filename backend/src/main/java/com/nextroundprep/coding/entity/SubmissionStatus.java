package com.nextroundprep.coding.entity;

/** Terminal (or in-flight) state of a whole submission; mirrors V8. */
public enum SubmissionStatus {
    QUEUED,
    RUNNING,
    /** Every test case ran to completion. Individual cases may still have failed. */
    COMPLETED,
    COMPILE_ERROR,
    RUNTIME_ERROR,
    TIME_LIMIT_EXCEEDED,
    MEMORY_LIMIT_EXCEEDED,
    /** The runner reported an error we could not classify. */
    FAILED,
    /** The runner is configured but unreachable or erroring. */
    RUNNER_UNAVAILABLE,
    /** No runner is configured at all. */
    RUNNER_NOT_CONFIGURED,
    /** Refused before dispatch: language not allowed, source too long, ... */
    REJECTED;

    public boolean isTerminal() {
        return this != QUEUED && this != RUNNING;
    }

    /** True when the submission produced usable per-test results. */
    public boolean producedResults() {
        return this == COMPLETED;
    }
}
