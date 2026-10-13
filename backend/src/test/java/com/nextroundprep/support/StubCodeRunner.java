package com.nextroundprep.support;

import com.nextroundprep.coding.entity.CodeLanguage;
import com.nextroundprep.coding.entity.ExecutionStatus;
import com.nextroundprep.coding.runner.CodeRunner;
import com.nextroundprep.coding.runner.ExecutionOutcome;
import com.nextroundprep.coding.runner.ExecutionRequest;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;

/**
 * A {@link CodeRunner} that records what it was asked to do and replies from
 * a script, so the execution flow can be tested without a sandbox.
 *
 * <p>Deliberately does <em>not</em> evaluate the submitted source: the point
 * of the test suite is the orchestration, the comparison and the answer-key
 * boundary, not a language runtime.
 */
public class StubCodeRunner implements CodeRunner {

    private final List<ExecutionRequest> requests = new ArrayList<>();

    private boolean available = true;

    private Set<CodeLanguage> supported = EnumSet.allOf(CodeLanguage.class);

    /** Produces the outcome for each execution, keyed on the request. */
    private Function<ExecutionRequest, ExecutionOutcome> responder =
            request -> ExecutionOutcome.ok("", null, 0, 1, 1024);

    @Override
    public String providerName() {
        return "stub";
    }

    @Override
    public boolean isAvailable() {
        return available;
    }

    @Override
    public Set<CodeLanguage> supportedLanguages() {
        return supported;
    }

    @Override
    public ExecutionOutcome execute(ExecutionRequest request) {
        requests.add(request);
        return responder.apply(request);
    }

    /** Resets the recorded calls and the scripted behaviour between tests. */
    public void reset() {
        requests.clear();
        available = true;
        supported = EnumSet.allOf(CodeLanguage.class);
        responder = request -> ExecutionOutcome.ok("", null, 0, 1, 1024);
    }

    public void setAvailable(boolean available) {
        this.available = available;
    }

    public void setSupported(Set<CodeLanguage> supported) {
        this.supported = supported;
    }

    public void respondWith(Function<ExecutionRequest, ExecutionOutcome> responder) {
        this.responder = responder;
    }

    /** Echoes the stdin back as stdout, so expected output can be controlled. */
    public void echoStdin() {
        this.responder =
                request ->
                        ExecutionOutcome.ok(
                                request.stdin() == null ? "" : request.stdin(), null, 0, 5, 2048);
    }

    public void failToCompile(String message) {
        this.responder = request -> ExecutionOutcome.compileError(message);
    }

    public void alwaysOutput(String stdout) {
        this.responder = request -> ExecutionOutcome.ok(stdout, null, 0, 3, 1024);
    }

    public void alwaysFail(ExecutionStatus status, String detail) {
        this.responder = request -> ExecutionOutcome.of(status, detail);
    }

    public List<ExecutionRequest> requests() {
        return List.copyOf(requests);
    }

    public int executionCount() {
        return requests.size();
    }
}
