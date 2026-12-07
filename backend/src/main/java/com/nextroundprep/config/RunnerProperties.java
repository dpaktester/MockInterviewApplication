package com.nextroundprep.config;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Isolated code-runner configuration.
 *
 * <p>Candidate code is never executed inside this JVM. These values are the
 * limits the backend <em>requests</em> from the external runner; the runner
 * enforces its own hard ceilings independently. See
 * {@code docs/code-execution-security.md}.
 */
@ConfigurationProperties(prefix = "nrp.runner")
public class RunnerProperties {

    /** When false, Run/Submit returns RUNNER_NOT_CONFIGURED instead of executing. */
    private boolean enabled = false;

    /** {@code judge0} or {@code none}. */
    private String provider = "none";

    private String baseUrl = "http://localhost:2358";

    private String authToken = "";

    private int timeoutSeconds = 20;

    /** Backend-side concurrency gate protecting the runner from overload. */
    private int maxConcurrent = 4;

    private int cpuTimeLimitSeconds = 5;

    private int wallTimeLimitSeconds = 10;

    private int memoryLimitMb = 256;

    private int maxProcesses = 32;

    /** Network access inside the sandbox. Must stay false except for debugging. */
    private boolean enableNetwork = false;

    private int maxSourceLength = 64_000;

    /** Runtime allowlist. A language absent from this list can never be executed. */
    private List<String> allowedLanguages =
            List.of("JAVA", "PYTHON", "JAVASCRIPT", "TYPESCRIPT", "CSHARP", "SQL");

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public String getProvider() {
        return provider;
    }

    public void setProvider(String provider) {
        this.provider = provider;
    }

    public String getBaseUrl() {
        return baseUrl;
    }

    public void setBaseUrl(String baseUrl) {
        this.baseUrl = baseUrl;
    }

    public String getAuthToken() {
        return authToken;
    }

    public void setAuthToken(String authToken) {
        this.authToken = authToken;
    }

    public int getTimeoutSeconds() {
        return timeoutSeconds;
    }

    public void setTimeoutSeconds(int timeoutSeconds) {
        this.timeoutSeconds = timeoutSeconds;
    }

    public int getMaxConcurrent() {
        return maxConcurrent;
    }

    public void setMaxConcurrent(int maxConcurrent) {
        this.maxConcurrent = maxConcurrent;
    }

    public int getCpuTimeLimitSeconds() {
        return cpuTimeLimitSeconds;
    }

    public void setCpuTimeLimitSeconds(int cpuTimeLimitSeconds) {
        this.cpuTimeLimitSeconds = cpuTimeLimitSeconds;
    }

    public int getWallTimeLimitSeconds() {
        return wallTimeLimitSeconds;
    }

    public void setWallTimeLimitSeconds(int wallTimeLimitSeconds) {
        this.wallTimeLimitSeconds = wallTimeLimitSeconds;
    }

    public int getMemoryLimitMb() {
        return memoryLimitMb;
    }

    public void setMemoryLimitMb(int memoryLimitMb) {
        this.memoryLimitMb = memoryLimitMb;
    }

    public int getMaxProcesses() {
        return maxProcesses;
    }

    public void setMaxProcesses(int maxProcesses) {
        this.maxProcesses = maxProcesses;
    }

    public boolean isEnableNetwork() {
        return enableNetwork;
    }

    public void setEnableNetwork(boolean enableNetwork) {
        this.enableNetwork = enableNetwork;
    }

    public int getMaxSourceLength() {
        return maxSourceLength;
    }

    public void setMaxSourceLength(int maxSourceLength) {
        this.maxSourceLength = maxSourceLength;
    }

    public List<String> getAllowedLanguages() {
        return allowedLanguages;
    }

    public void setAllowedLanguages(List<String> allowedLanguages) {
        this.allowedLanguages = allowedLanguages;
    }
}
