package com.nextroundprep.config;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * Fail-fast guard that refuses to start a production deployment carrying
 * development defaults.
 *
 * <p>This exists because the single most common way a project like this leaks
 * is shipping the sample {@code .env} to a real environment. Validation runs
 * only under the {@code prod} profile so local development stays frictionless.
 */
@Component
@Profile("prod")
public class ProductionConfigGuard implements InitializingBean {

    private static final Logger log = LoggerFactory.getLogger(ProductionConfigGuard.class);

    /** Passwords that obviously came from the sample configuration. */
    private static final Set<String> FORBIDDEN_DB_PASSWORDS = Set.of(
            "change-me-in-your-local-env",
            "nrp_dev_password",
            "postgres",
            "password",
            "changeme");

    private final JwtProperties jwtProperties;
    private final CorsProperties corsProperties;
    private final SeedDataConfiguration seedDataConfiguration;
    private final String datasourcePassword;

    public ProductionConfigGuard(
            JwtProperties jwtProperties,
            CorsProperties corsProperties,
            SeedDataConfiguration seedDataConfiguration,
            org.springframework.core.env.Environment environment) {
        this.jwtProperties = jwtProperties;
        this.corsProperties = corsProperties;
        this.seedDataConfiguration = seedDataConfiguration;
        this.datasourcePassword = environment.getProperty("spring.datasource.password", "");
    }

    @Override
    public void afterPropertiesSet() {
        validateJwtSecret();
        validateDatabasePassword();
        validateCorsOrigins();
        validateDemoDataDisabled();
        log.info("Production configuration guard passed.");
    }

    private void validateDemoDataDisabled() {
        // The prod profile does not configure the seed location, so this is a
        // second line rather than the only one. It exists because the demo
        // accounts have published passwords: if anything ever did put the
        // location back, failing to start is the right outcome.
        if (seedDataConfiguration.isDemoData()) {
            throw new IllegalStateException(
                    "NRP_SEED_DEMO_DATA must be false under the 'prod' profile: the demo accounts"
                            + " have publicly documented passwords.");
        }
    }

    private void validateJwtSecret() {
        String secret = jwtProperties.getSecret();
        if (secret == null || secret.isBlank()) {
            throw new IllegalStateException(
                    "NRP_JWT_SECRET must be set when running with the 'prod' profile.");
        }
        if (JwtProperties.DEV_PLACEHOLDER_SECRET.equals(secret)) {
            throw new IllegalStateException(
                    "NRP_JWT_SECRET is still the development placeholder. "
                            + "Generate a unique secret before deploying.");
        }
        int byteLength = secret.getBytes(StandardCharsets.UTF_8).length;
        if (byteLength < JwtProperties.MIN_SECRET_LENGTH) {
            throw new IllegalStateException(
                    "NRP_JWT_SECRET must be at least " + JwtProperties.MIN_SECRET_LENGTH
                            + " bytes for HMAC-SHA256 (got " + byteLength + ").");
        }
    }

    private void validateDatabasePassword() {
        if (datasourcePassword == null || datasourcePassword.isBlank()) {
            throw new IllegalStateException(
                    "NRP_DB_PASSWORD must be set when running with the 'prod' profile.");
        }
        if (FORBIDDEN_DB_PASSWORDS.contains(datasourcePassword.toLowerCase())) {
            throw new IllegalStateException(
                    "NRP_DB_PASSWORD is a well-known development default. Change it before deploying.");
        }
    }

    private void validateCorsOrigins() {
        List<String> origins = corsProperties.getAllowedOrigins();
        if (origins == null || origins.isEmpty()) {
            throw new IllegalStateException(
                    "NRP_CORS_ALLOWED_ORIGINS must list the exact browser origins in production.");
        }
        for (String origin : origins) {
            if ("*".equals(origin.trim())) {
                throw new IllegalStateException(
                        "NRP_CORS_ALLOWED_ORIGINS must not contain '*': the API is served with credentials.");
            }
        }
    }
}
