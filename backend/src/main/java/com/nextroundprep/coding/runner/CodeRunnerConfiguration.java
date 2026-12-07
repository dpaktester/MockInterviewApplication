package com.nextroundprep.coding.runner;

import com.nextroundprep.config.RunnerProperties;
import java.time.Duration;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.web.client.ClientHttpRequestFactorySettings;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.boot.web.client.ClientHttpRequestFactories;
import org.springframework.http.client.ClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

/**
 * Chooses the code runner for this deployment.
 *
 * <p>The selection fails closed: anything other than an explicitly enabled,
 * recognised provider yields {@link DisabledCodeRunner}. A typo in
 * {@code nrp.runner.provider} therefore refuses execution rather than
 * silently choosing something else.
 */
@Configuration(proxyBeanMethods = false)
public class CodeRunnerConfiguration {

    private static final Logger log = LoggerFactory.getLogger(CodeRunnerConfiguration.class);

    @Bean
    public CodeRunner codeRunner(RunnerProperties properties, RestClient.Builder builder) {
        if (!properties.isEnabled()) {
            log.info("Code execution disabled (nrp.runner.enabled=false); using DisabledCodeRunner");
            return new DisabledCodeRunner();
        }
        String provider =
                properties.getProvider() == null
                        ? ""
                        : properties.getProvider().trim().toLowerCase(Locale.ROOT);
        if (!"judge0".equals(provider)) {
            log.warn(
                    "Unknown code runner provider '{}'; refusing to execute candidate code",
                    properties.getProvider());
            return new DisabledCodeRunner();
        }
        log.info("Code execution enabled via judge0 at {}", properties.getBaseUrl());
        return new Judge0CodeRunner(judge0Client(properties, builder), properties);
    }

    private RestClient judge0Client(RunnerProperties properties, RestClient.Builder builder) {
        Duration timeout = Duration.ofSeconds(properties.getTimeoutSeconds());
        ClientHttpRequestFactory factory =
                ClientHttpRequestFactories.get(
                        ClientHttpRequestFactorySettings.DEFAULTS
                                .withConnectTimeout(Duration.ofSeconds(5))
                                .withReadTimeout(timeout));
        RestClient.Builder configured =
                builder.clone().baseUrl(properties.getBaseUrl()).requestFactory(factory);
        if (properties.getAuthToken() != null && !properties.getAuthToken().isBlank()) {
            configured = configured.defaultHeader("X-Auth-Token", properties.getAuthToken());
        }
        return configured.build();
    }
}
