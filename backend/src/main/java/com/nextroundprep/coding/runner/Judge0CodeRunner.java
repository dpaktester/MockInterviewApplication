package com.nextroundprep.coding.runner;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.nextroundprep.coding.entity.CodeLanguage;
import com.nextroundprep.config.RunnerProperties;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;

/**
 * Adapter for a self-hosted <a href="https://judge0.com">Judge0</a> instance.
 *
 * <p>The sandbox guarantees — non-root, no privileged containers, disabled
 * networking, CPU/memory/process caps, per-execution cleanup — are properties
 * of that deployment, configured in {@code docker/code-runner/}. This class
 * only requests limits and translates results; it never relaxes anything the
 * runner enforces.
 *
 * <p>Submissions are created with {@code wait=true}, so a single synchronous
 * call returns the verdict. The HTTP timeout is bounded by
 * {@code nrp.runner.timeout-seconds}, which must exceed the wall-clock limit.
 */
public class Judge0CodeRunner implements CodeRunner {

    private static final Logger log = LoggerFactory.getLogger(Judge0CodeRunner.class);

    /** Judge0 CE language ids. Keep in step with the runner image. */
    private static final Map<CodeLanguage, Integer> LANGUAGE_IDS = new EnumMap<>(CodeLanguage.class);

    static {
        LANGUAGE_IDS.put(CodeLanguage.C, 50);
        LANGUAGE_IDS.put(CodeLanguage.CSHARP, 51);
        LANGUAGE_IDS.put(CodeLanguage.CPP, 54);
        LANGUAGE_IDS.put(CodeLanguage.GO, 60);
        LANGUAGE_IDS.put(CodeLanguage.JAVA, 62);
        LANGUAGE_IDS.put(CodeLanguage.JAVASCRIPT, 63);
        LANGUAGE_IDS.put(CodeLanguage.PHP, 68);
        LANGUAGE_IDS.put(CodeLanguage.PYTHON, 71);
        LANGUAGE_IDS.put(CodeLanguage.RUBY, 72);
        LANGUAGE_IDS.put(CodeLanguage.TYPESCRIPT, 74);
        LANGUAGE_IDS.put(CodeLanguage.KOTLIN, 78);
        LANGUAGE_IDS.put(CodeLanguage.SQL, 82);
        LANGUAGE_IDS.put(CodeLanguage.BASH, 46);
    }

    private final RestClient client;
    private final RunnerProperties properties;

    public Judge0CodeRunner(RestClient client, RunnerProperties properties) {
        this.client = client;
        this.properties = properties;
    }

    @Override
    public String providerName() {
        return "judge0";
    }

    @Override
    public boolean isAvailable() {
        return true;
    }

    @Override
    public Set<CodeLanguage> supportedLanguages() {
        return LANGUAGE_IDS.keySet();
    }

    @Override
    public ExecutionOutcome execute(ExecutionRequest request) {
        Integer languageId = LANGUAGE_IDS.get(request.language());
        if (languageId == null) {
            return ExecutionOutcome.of(
                    com.nextroundprep.coding.entity.ExecutionStatus.INTERNAL_ERROR,
                    "No runner mapping for language " + request.language());
        }
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("language_id", languageId);
        body.put("source_code", request.sourceCode());
        body.put("stdin", request.stdin() == null ? "" : request.stdin());
        body.put("cpu_time_limit", request.cpuTimeLimitSeconds());
        body.put("wall_time_limit", request.wallTimeLimitSeconds());
        body.put("memory_limit", request.memoryLimitMb() * 1024);
        body.put("enable_network", request.enableNetwork());
        body.put("max_processes_and_or_threads", properties.getMaxProcesses());

        try {
            Judge0Response response =
                    client.post()
                            .uri(
                                    uriBuilder ->
                                            uriBuilder
                                                    .path("/submissions")
                                                    .queryParam("base64_encoded", "false")
                                                    .queryParam("wait", "true")
                                                    .build())
                            .contentType(MediaType.APPLICATION_JSON)
                            .body(body)
                            .retrieve()
                            .body(Judge0Response.class);
            if (response == null) {
                return ExecutionOutcome.of(
                        com.nextroundprep.coding.entity.ExecutionStatus.INTERNAL_ERROR,
                        "Runner returned an empty response");
            }
            return translate(response);
        } catch (RuntimeException ex) {
            // Deliberately logged without the candidate source and without the
            // response body, which may echo it back.
            log.warn("Judge0 execution failed: {}", ex.getClass().getSimpleName());
            return ExecutionOutcome.of(
                    com.nextroundprep.coding.entity.ExecutionStatus.INTERNAL_ERROR,
                    "The code runner is unreachable");
        }
    }

    /** Maps a Judge0 verdict onto our status vocabulary. */
    static ExecutionOutcome translate(Judge0Response response) {
        int statusId = response.status() == null ? 13 : response.status().id();
        Integer timeMs = millis(response.time());
        Integer memoryKb = response.memory() == null ? null : (int) Math.round(response.memory());
        return switch (statusId) {
            case 3, 4 ->
                    // Accepted / Wrong Answer: Judge0 compared against its own
                    // expected_output, which we never send. Correctness is our
                    // comparator's decision, so both mean "the program ran".
                    ExecutionOutcome.ok(
                            response.stdout(),
                            response.stderr(),
                            response.exitCode(),
                            timeMs,
                            memoryKb);
            case 5 ->
                    ExecutionOutcome.of(
                            com.nextroundprep.coding.entity.ExecutionStatus.TIME_LIMIT_EXCEEDED,
                            "Time limit exceeded");
            case 6 -> ExecutionOutcome.compileError(response.compileOutput());
            case 7, 8, 9, 10, 11, 12 ->
                    new ExecutionOutcome(
                            com.nextroundprep.coding.entity.ExecutionStatus.RUNTIME_ERROR,
                            response.stdout(),
                            response.stderr(),
                            response.compileOutput(),
                            response.exitCode(),
                            timeMs,
                            memoryKb,
                            response.status() == null
                                    ? "Runtime error"
                                    : response.status().description());
            default ->
                    ExecutionOutcome.of(
                            com.nextroundprep.coding.entity.ExecutionStatus.INTERNAL_ERROR,
                            "The runner could not complete this execution");
        };
    }

    /** Judge0 reports seconds as a decimal string, e.g. {@code "0.042"}. */
    private static Integer millis(String seconds) {
        if (seconds == null || seconds.isBlank()) {
            return null;
        }
        try {
            return (int) Math.round(Double.parseDouble(seconds.trim()) * 1000);
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Judge0Response(
            String stdout,
            String stderr,
            @JsonProperty("compile_output") String compileOutput,
            @JsonProperty("exit_code") Integer exitCode,
            String time,
            Double memory,
            Judge0Status status) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Judge0Status(int id, String description) {}
}
