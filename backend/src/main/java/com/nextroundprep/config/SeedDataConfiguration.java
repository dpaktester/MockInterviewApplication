package com.nextroundprep.config;

import java.util.Arrays;
import java.util.List;
import org.flywaydb.core.api.configuration.FluentConfiguration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.flyway.FlywayConfigurationCustomizer;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * Makes {@code NRP_SEED_DEMO_DATA} actually control demo seeding.
 *
 * <p>The seed migrations live in {@code classpath:db/seed} and are appended to
 * the Flyway locations by the {@code dev} and {@code docker} profiles. Profile
 * selection alone is too coarse: a reviewer who wants the docker stack without
 * demo accounts has no way to say so, and {@code docker-compose.prod.yml} sets
 * {@code NRP_SEED_DEMO_DATA=false} expecting it to mean something.
 *
 * <p>So the flag is honoured here rather than in YAML, where it cannot branch.
 * When it is false the seed location is removed from whatever the active
 * profile configured, which leaves schema migrations untouched.
 *
 * <p>This only affects a database that has not been seeded yet. Flyway records
 * applied migrations in its history table, so turning the flag off after the
 * fact does not remove demo data that is already there - it only stops more
 * being added. Removing seeded data is a restore, not a configuration change,
 * and the deployment guide says so.
 */
@Configuration
@ConfigurationProperties(prefix = "nrp.seed")
public class SeedDataConfiguration implements FlywayConfigurationCustomizer {

    private static final Logger log = LoggerFactory.getLogger(SeedDataConfiguration.class);

    private static final String SEED_LOCATION = "db/seed";

    /** Bound from {@code NRP_SEED_DEMO_DATA}; see {@code application.yml}. */
    private boolean demoData = false;

    @Override
    public void customize(FluentConfiguration configuration) {
        List<String> configured =
                Arrays.stream(configuration.getLocations()).map(Object::toString).toList();

        if (demoData) {
            if (containsSeedLocation(configured)) {
                log.info("Demo seed data is enabled; Flyway locations: {}", configured);
            } else {
                // The flag is on but the active profile never added the
                // location. Saying so is better than silently doing nothing,
                // because the operator asked for demo data and will not get it.
                log.warn(
                        "NRP_SEED_DEMO_DATA is true but no seed location is configured for the"
                                + " active profile. No demo data will be loaded. Locations: {}",
                        configured);
            }
            return;
        }

        if (!containsSeedLocation(configured)) {
            return;
        }

        String[] withoutSeed =
                configured.stream()
                        .filter(location -> !isSeedLocation(location))
                        .toArray(String[]::new);
        configuration.locations(withoutSeed);
        log.info(
                "Demo seed data is disabled; Flyway locations reduced to {}",
                Arrays.toString(withoutSeed));
    }

    private boolean containsSeedLocation(List<String> locations) {
        return locations.stream().anyMatch(this::isSeedLocation);
    }

    private boolean isSeedLocation(String location) {
        return location.endsWith(SEED_LOCATION);
    }

    public boolean isDemoData() {
        return demoData;
    }

    public void setDemoData(boolean demoData) {
        this.demoData = demoData;
    }
}
