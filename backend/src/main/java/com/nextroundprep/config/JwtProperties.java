package com.nextroundprep.config;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * JWT signing and lifetime configuration.
 *
 * <p>The secret is supplied exclusively through the {@code NRP_JWT_SECRET}
 * environment variable. {@link ProductionConfigGuard} refuses to start the
 * application under the {@code prod} profile if it is missing, too short, or
 * still set to the development placeholder.
 */
@Validated
@ConfigurationProperties(prefix = "nrp.jwt")
public class JwtProperties {

    /** Minimum key length for HMAC-SHA256 (RFC 7518 section 3.2). */
    public static final int MIN_SECRET_LENGTH = 32;

    /** The development placeholder that must never reach production. */
    public static final String DEV_PLACEHOLDER_SECRET =
            "dev-only-insecure-jwt-secret-change-me-0123456789abcdef";

    @NotBlank
    private String secret;

    @NotBlank
    private String issuer = "next-round-prep";

    @Min(1)
    private int accessTokenTtlMinutes = 15;

    @Min(1)
    private int refreshTokenTtlDays = 14;

    public String getSecret() {
        return secret;
    }

    public void setSecret(String secret) {
        this.secret = secret;
    }

    public String getIssuer() {
        return issuer;
    }

    public void setIssuer(String issuer) {
        this.issuer = issuer;
    }

    public int getAccessTokenTtlMinutes() {
        return accessTokenTtlMinutes;
    }

    public void setAccessTokenTtlMinutes(int accessTokenTtlMinutes) {
        this.accessTokenTtlMinutes = accessTokenTtlMinutes;
    }

    public int getRefreshTokenTtlDays() {
        return refreshTokenTtlDays;
    }

    public void setRefreshTokenTtlDays(int refreshTokenTtlDays) {
        this.refreshTokenTtlDays = refreshTokenTtlDays;
    }
}
