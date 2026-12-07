package com.nextroundprep.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Optional AI provider configuration.
 *
 * <p>No paid API key is required to run or explore the platform. When
 * {@code enabled} is false every AI-backed capability falls back to a
 * deterministic rule-based implementation.
 */
@ConfigurationProperties(prefix = "nrp.ai")
public class AiProperties {

    private boolean enabled = false;

    /** {@code openai-compatible} or {@code none}. */
    private String provider = "none";

    private String baseUrl = "https://api.openai.com/v1";

    /** Supplied via NRP_AI_API_KEY only. Never logged, never persisted. */
    private String apiKey = "";

    private String model = "gpt-4o-mini";

    private int timeoutSeconds = 30;

    private int maxOutputTokens = 1024;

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

    public String getApiKey() {
        return apiKey;
    }

    public void setApiKey(String apiKey) {
        this.apiKey = apiKey;
    }

    public String getModel() {
        return model;
    }

    public void setModel(String model) {
        this.model = model;
    }

    public int getTimeoutSeconds() {
        return timeoutSeconds;
    }

    public void setTimeoutSeconds(int timeoutSeconds) {
        this.timeoutSeconds = timeoutSeconds;
    }

    public int getMaxOutputTokens() {
        return maxOutputTokens;
    }

    public void setMaxOutputTokens(int maxOutputTokens) {
        this.maxOutputTokens = maxOutputTokens;
    }

    /** True only when AI is switched on AND a key is actually present. */
    public boolean isUsable() {
        return enabled
                && apiKey != null
                && !apiKey.isBlank()
                && provider != null
                && !"none".equalsIgnoreCase(provider);
    }
}
