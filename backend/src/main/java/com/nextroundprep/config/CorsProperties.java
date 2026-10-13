package com.nextroundprep.config;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Allowed browser origins. Wildcards are deliberately unsupported because the
 * API is served with credentials; {@link ProductionConfigGuard} rejects
 * {@code *} under the {@code prod} profile.
 */
@ConfigurationProperties(prefix = "nrp.cors")
public class CorsProperties {

    private List<String> allowedOrigins = List.of("http://localhost:5173");

    public List<String> getAllowedOrigins() {
        return allowedOrigins;
    }

    public void setAllowedOrigins(List<String> allowedOrigins) {
        this.allowedOrigins = allowedOrigins;
    }
}
