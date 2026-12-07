package com.nextroundprep.coding.runner;

import com.nextroundprep.coding.entity.CodeLanguage;
import com.nextroundprep.coding.entity.ExecutionStatus;
import java.util.Set;

/**
 * The fail-closed default.
 *
 * <p>Active whenever {@code nrp.runner.enabled} is false or the provider is
 * {@code none}. Every execution is refused with a clear, actionable status
 * instead of silently falling back to in-process evaluation. The IDE stays
 * usable — candidates can still write and save code — and the API surfaces
 * {@code 422 RUNNER_NOT_CONFIGURED}.
 */
public class DisabledCodeRunner implements CodeRunner {

    static final String DETAIL =
            "Code execution is not configured on this environment. "
                    + "Set nrp.runner.enabled=true and start the code-runner stack.";

    @Override
    public String providerName() {
        return "none";
    }

    @Override
    public boolean isAvailable() {
        return false;
    }

    @Override
    public Set<CodeLanguage> supportedLanguages() {
        return Set.of();
    }

    @Override
    public ExecutionOutcome execute(ExecutionRequest request) {
        return ExecutionOutcome.of(ExecutionStatus.INTERNAL_ERROR, DETAIL);
    }
}
