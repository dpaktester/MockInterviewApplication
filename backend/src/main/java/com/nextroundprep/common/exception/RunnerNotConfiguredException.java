package com.nextroundprep.common.exception;

import com.nextroundprep.common.error.ErrorCode;

/**
 * Code execution was requested while no runner is configured or reachable.
 *
 * <p>There is deliberately no in-process fallback: running candidate-supplied
 * source inside the API JVM would hand an attacker the application's own
 * credentials and network position. Refusing the request is the correct
 * degraded behaviour.
 */
public class RunnerNotConfiguredException extends ApiException {

    public RunnerNotConfiguredException(String message) {
        super(ErrorCode.RUNNER_NOT_CONFIGURED, message);
    }
}
