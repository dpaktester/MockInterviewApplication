package com.nextroundprep.coding.entity;

/** Outcome of a single test case; mirrors {@code ck_exec_results_status} in V8. */
public enum ExecutionStatus {
    PASSED,
    FAILED,
    COMPILE_ERROR,
    RUNTIME_ERROR,
    TIME_LIMIT_EXCEEDED,
    MEMORY_LIMIT_EXCEEDED,
    INTERNAL_ERROR,
    /** Not executed, because an earlier case failed to compile. */
    SKIPPED
}
