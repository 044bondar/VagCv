package com.vagcv.garage.integration;

import java.time.Duration;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** Налаштування інтеграції з analytics-service. Значення за замовчуванням - для локального запуску. */
@ConfigurationProperties(prefix = "integration.analytics")
@Getter
@Setter
public class AnalyticsClientProperties {

    /** http | grpc */
    private String client = "http";
    private Http http = new Http();
    private Grpc grpc = new Grpc();

    @Getter
    @Setter
    public static class Http {
        private String baseUrl = "http://localhost:8081";
        private Duration connectTimeout = Duration.ofSeconds(2);
        private Duration readTimeout = Duration.ofSeconds(3);
    }

    @Getter
    @Setter
    public static class Grpc {
        private String target = "localhost:9091";
        private Duration deadline = Duration.ofSeconds(3);
    }
}
