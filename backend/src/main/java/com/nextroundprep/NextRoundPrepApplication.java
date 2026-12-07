package com.nextroundprep;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Next Round Prep - mock interview preparation platform.
 *
 * <p>Modular monolith. Each feature package ({@code user}, {@code catalog},
 * {@code question}, {@code assessment}, ...) owns its entities, repositories,
 * services, DTOs and controllers. Cross-package access goes through services,
 * never repositories, so module boundaries stay enforceable.
 */
@SpringBootApplication
@ConfigurationPropertiesScan
@EnableJpaAuditing(auditorAwareRef = "springSecurityAuditorAware")
@EnableAsync
@EnableScheduling
public class NextRoundPrepApplication {

    public static void main(String[] args) {
        SpringApplication.run(NextRoundPrepApplication.class, args);
    }
}
