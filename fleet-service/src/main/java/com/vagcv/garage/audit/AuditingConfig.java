package com.vagcv.garage.audit;

import java.time.Clock;
import java.time.temporal.TemporalAccessor;
import java.util.Optional;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.auditing.DateTimeProvider;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;

/**
 * Вмикає Spring Data JPA Auditing. Час береться з того ж Clock, що й решта застосунку (тести підміняють його),
 * автор - з {@link CurrentAuditor}.
 */
@Configuration
@EnableJpaAuditing(auditorAwareRef = "currentAuditor", dateTimeProviderRef = "auditDateTimeProvider")
public class AuditingConfig {

    @Bean
    DateTimeProvider auditDateTimeProvider(Clock clock) {
        return () -> Optional.<TemporalAccessor>of(clock.instant());
    }
}
