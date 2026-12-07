package com.nextroundprep.coding.runner;

import com.nextroundprep.coding.entity.CodeLanguage;

/**
 * One execution of one program against one stdin.
 *
 * <p>The limits are what the backend <em>requests</em>. The runner enforces
 * its own hard ceilings independently, so a tampered request cannot widen
 * them. See {@code docs/code-execution-security.md}.
 */
public record ExecutionRequest(
        CodeLanguage language,
        String sourceCode,
        String stdin,
        int cpuTimeLimitSeconds,
        int wallTimeLimitSeconds,
        int memoryLimitMb,
        boolean enableNetwork) {}
