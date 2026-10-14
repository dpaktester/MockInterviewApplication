package com.nextroundprep.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Per-principal request rate limits (spec 16). */
@ConfigurationProperties(prefix = "nrp.rate-limit")
public class RateLimitProperties {

    private boolean enabled = true;

    /**
     * Whether {@code X-Forwarded-For} may identify the caller.
     *
     * <p>Off by default, because the header is trivially forged and trusting
     * it would let one attacker rotate a header value and never be limited.
     * Turn it on only when every request reaches the application through a
     * reverse proxy that overwrites the header — which is the case for the
     * bundled compose stack, where nginx fronts the API.
     */
    private boolean trustForwardedFor = false;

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

    public boolean isTrustForwardedFor() {
        return trustForwardedFor;
    }

    public void setTrustForwardedFor(boolean trustForwardedFor) {
        this.trustForwardedFor = trustForwardedFor;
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
