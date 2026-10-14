package com.nextroundprep.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Arrays;
import java.util.List;
import org.flywaydb.core.api.configuration.FluentConfiguration;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

/**
 * NRP_SEED_DEMO_DATA is referenced by the README, the deployment checklist,
 * the e2e guide and three compose files. These tests exist because it was
 * documented for some time before anything read it, and a configuration flag
 * that does nothing is worse than one that does not exist.
 */
class SeedDataConfigurationTest {

    private static String[] locationsOf(FluentConfiguration configuration) {
        return Arrays.stream(configuration.getLocations())
                .map(Object::toString)
                .toArray(String[]::new);
    }

    private static ProductionConfigGuard guardWith(SeedDataConfiguration seed) {
        JwtProperties jwt = new JwtProperties();
        jwt.setSecret("a-production-secret-that-is-long-enough-0123456789");
        CorsProperties cors = new CorsProperties();
        cors.setAllowedOrigins(List.of("https://interviews.example.com"));
        MockEnvironment environment = new MockEnvironment();
        environment.setProperty("spring.datasource.password", "a-real-production-password");
        return new ProductionConfigGuard(jwt, cors, seed, environment);
    }

    @Test
    @DisplayName("the seed location is removed when demo data is disabled")
    void stripsSeedLocationWhenDisabled() {
        SeedDataConfiguration config = new SeedDataConfiguration();
        config.setDemoData(false);

        FluentConfiguration flyway =
                new FluentConfiguration().locations("classpath:db/migration", "classpath:db/seed");
        config.customize(flyway);

        assertThat(locationsOf(flyway)).containsExactly("classpath:db/migration");
    }

    @Test
    @DisplayName("the seed location is kept when demo data is enabled")
    void keepsSeedLocationWhenEnabled() {
        SeedDataConfiguration config = new SeedDataConfiguration();
        config.setDemoData(true);

        FluentConfiguration flyway =
                new FluentConfiguration().locations("classpath:db/migration", "classpath:db/seed");
        config.customize(flyway);

        assertThat(locationsOf(flyway))
                .containsExactly("classpath:db/migration", "classpath:db/seed");
    }

    @Test
    @DisplayName("schema migrations are never removed")
    void neverRemovesSchemaMigrations() {
        SeedDataConfiguration config = new SeedDataConfiguration();
        config.setDemoData(false);

        FluentConfiguration flyway = new FluentConfiguration().locations("classpath:db/migration");
        config.customize(flyway);

        assertThat(locationsOf(flyway)).containsExactly("classpath:db/migration");
    }

    @Test
    @DisplayName("demo data defaults to off")
    void defaultsToOff() {
        // The default has to be the safe one: a profile that has not asked for
        // demo accounts must not inherit them.
        assertThat(new SeedDataConfiguration().isDemoData()).isFalse();
    }

    @Test
    @DisplayName("production refuses to start with demo data enabled")
    void productionGuardRejectsDemoData() {
        SeedDataConfiguration seed = new SeedDataConfiguration();
        seed.setDemoData(true);

        assertThatThrownBy(guardWith(seed)::afterPropertiesSet)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("NRP_SEED_DEMO_DATA");
    }

    @Test
    @DisplayName("production starts when demo data is disabled")
    void productionGuardAcceptsDisabledDemoData() {
        SeedDataConfiguration seed = new SeedDataConfiguration();
        seed.setDemoData(false);

        guardWith(seed).afterPropertiesSet();
    }
}
