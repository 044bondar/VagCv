package com.vagcv.garage.integration.resilience;

import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.core.registry.EntryAddedEvent;
import io.github.resilience4j.core.registry.EntryRemovedEvent;
import io.github.resilience4j.core.registry.EntryReplacedEvent;
import io.github.resilience4j.core.registry.RegistryEventConsumer;
import io.github.resilience4j.retry.Retry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Журнал роботи стійкості: окремий рядок для КОЖНОЇ повторної спроби та для КОЖНОЇ зміни стану вимикача.
 * Spring Boot стартер сам підхоплює бінів RegistryEventConsumer і підписує його на кожен створений Retry / CircuitBreaker.
 */
@Configuration
public class ResilienceLoggingConfig {

    private static final Logger log = LoggerFactory.getLogger("com.vagcv.garage.resilience");

    @Bean
    public RegistryEventConsumer<Retry> retryLogging() {
        return new RegistryEventConsumer<>() {
            @Override
            public void onEntryAddedEvent(EntryAddedEvent<Retry> event) {
                event.getAddedEntry().getEventPublisher()
                        .onRetry(e -> log.warn("RETRY '{}': attempt #{} failed ({}), next attempt in {} ms",
                                e.getName(), e.getNumberOfRetryAttempts(), describe(e.getLastThrowable()),
                                e.getWaitInterval().toMillis()))
                        .onError(e -> log.error("RETRY '{}': giving up after {} attempts ({})",
                                e.getName(), e.getNumberOfRetryAttempts(), describe(e.getLastThrowable())));
            }

            @Override
            public void onEntryRemovedEvent(EntryRemovedEvent<Retry> event) {
                // нічого: екземпляри не видаляються
            }

            @Override
            public void onEntryReplacedEvent(EntryReplacedEvent<Retry> event) {
                // нічого: екземпляри не замінюються
            }
        };
    }

    @Bean
    public RegistryEventConsumer<CircuitBreaker> circuitBreakerLogging() {
        return new RegistryEventConsumer<>() {
            @Override
            public void onEntryAddedEvent(EntryAddedEvent<CircuitBreaker> event) {
                event.getAddedEntry().getEventPublisher()
                        .onStateTransition(e -> log.warn("CIRCUIT BREAKER '{}': state {} -> {}",
                                e.getCircuitBreakerName(),
                                e.getStateTransition().getFromState(), e.getStateTransition().getToState()))
                        .onCallNotPermitted(e -> log.warn(
                                "CIRCUIT BREAKER '{}': call rejected (OPEN), analytics-service was NOT called",
                                e.getCircuitBreakerName()));
            }

            @Override
            public void onEntryRemovedEvent(EntryRemovedEvent<CircuitBreaker> event) {
                // нічого
            }

            @Override
            public void onEntryReplacedEvent(EntryReplacedEvent<CircuitBreaker> event) {
                // нічого
            }
        };
    }

    private static String describe(Throwable t) {
        return t == null ? "unknown" : t.getClass().getSimpleName() + ": " + t.getMessage();
    }
}
