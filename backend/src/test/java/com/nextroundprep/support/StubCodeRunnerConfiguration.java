package com.nextroundprep.support;

import com.nextroundprep.coding.runner.CodeRunner;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/**
 * Replaces the real runner with {@link StubCodeRunner} for the whole test
 * context.
 *
 * <p>Imported explicitly rather than applied globally, so a test that wants
 * to assert the fail-closed default can still get it.
 */
@TestConfiguration(proxyBeanMethods = false)
public class StubCodeRunnerConfiguration {

    @Bean
    @Primary
    public CodeRunner stubCodeRunner() {
        return new StubCodeRunner();
    }
}
