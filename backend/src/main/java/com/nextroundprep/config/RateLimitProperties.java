package com.nextroundprep.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Per-principal request rate limits (spec 16). */
@ConfigurationProperties(prefix = "nrp.rate-limit")
public class RateLimitProperties {

    private boolean enabled = true;

    /** Login / register / refresh / password-reset endpoints. */
    private int authRequestsPerMinute = 10;

    /** General authenticated API traffic. */
    private int apiRequestsPerMinute = 300;

    /** Code execution is the most expensive operation, so it is throttled hardest. */
    private int codeRunPerMinute = 12;

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public int getAuthRequestsPerMinute() {
        return authRequestsPerMinute;
    }

    public void setAuthRequestsPerMinute(int authRequestsPerMinute) {
        this.authRequestsPerMinute = authRequestsPerMinute;
    }

    public int getApiRequestsPerMinute() {
        return apiRequestsPerMinute;
    }

    public void setApiRequestsPerMinute(int apiRequestsPerMinute) {
        this.apiRequestsPerMinute = apiRequestsPerMinute;
    }

    public int getCodeRunPerMinute() {
        return codeRunPerMinute;
    }

    public void setCodeRunPerMinute(int codeRunPerMinute) {
        this.codeRunPerMinute = codeRunPerMinute;
    }
}
