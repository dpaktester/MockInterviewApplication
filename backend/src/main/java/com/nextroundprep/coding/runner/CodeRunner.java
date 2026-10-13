package com.nextroundprep.coding.runner;

import com.nextroundprep.coding.entity.CodeLanguage;
import java.util.Set;

/**
 * The boundary between this application and candidate code.
 *
 * <p>Implementations must dispatch to an isolated sandbox. Executing
 * candidate source inside this JVM, the frontend server or the database
 * container is prohibited by spec §9; there is deliberately no in-process
 * implementation of this interface, and {@link DisabledCodeRunner} is the
 * default so a misconfigured deployment fails closed rather than falling back
 * to something unsafe.
 */
public interface CodeRunner {

    /** Stable identifier persisted on each submission for audit. */
    String providerName();

    /** False when no runner is configured, or the configured one is unreachable. */
    boolean isAvailable();

    /** Languages this provider can actually execute. */
    Set<CodeLanguage> supportedLanguages();

    /**
     * Executes one program. Implementations must not throw for ordinary
     * failures — a compile error, timeout or unreachable runner is reported
     * as an {@link ExecutionOutcome} so the submission history stays
     * complete.
     */
    ExecutionOutcome execute(ExecutionRequest request);
}
