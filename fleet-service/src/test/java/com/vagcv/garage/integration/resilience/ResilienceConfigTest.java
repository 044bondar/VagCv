package com.vagcv.garage.integration.resilience;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

/** Усі числові параметри стійкості лежать у application.yml, а не в коді. */
class ResilienceConfigTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withInitializer(new ConfigDataApplicationContextInitializer());

    @Test
    void retryParametersAreConfigured() {
        runner.run(ctx -> {
            var env = ctx.getEnvironment();
            assertThat(env.getProperty("resilience4j.retry.instances.analytics.max-attempts", Integer.class)).isEqualTo(3);
            assertThat(env.getProperty("resilience4j.retry.instances.analytics.wait-duration")).isEqualTo("300ms");
            assertThat(env.getProperty("resilience4j.retry.instances.analytics.retry-exceptions[0]"))
                    .endsWith("RemoteUnavailableException");
        });
    }

    @Test
    void circuitBreakerParametersAreConfigured() {
        runner.run(ctx -> {
            String prefix = "resilience4j.circuitbreaker.instances.analytics.";
            var env = ctx.getEnvironment();
            assertThat(env.getProperty(prefix + "sliding-window-size", Integer.class)).isEqualTo(6);
            assertThat(env.getProperty(prefix + "minimum-number-of-calls", Integer.class)).isEqualTo(4);
            assertThat(env.getProperty(prefix + "failure-rate-threshold", Integer.class)).isEqualTo(50);
            assertThat(env.getProperty(prefix + "wait-duration-in-open-state")).isEqualTo("20s");
            assertThat(env.getProperty(prefix + "permitted-number-of-calls-in-half-open-state", Integer.class)).isEqualTo(2);
            assertThat(env.getProperty(prefix + "ignore-exceptions[0]")).endsWith("RemoteNotFoundException");
        });
    }
}
