package com.vagcv.garage.integration;

import com.vagcv.garage.integration.grpc.GrpcAnalyticsAdapter;
import com.vagcv.garage.integration.http.HttpAnalyticsAdapter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Єдине місце вибору адаптера. Решта коду залежить лише від портів (MarketPriceLookup, VinHistoryLookup,
 * PartsStockLookup) і не знає, HTTP це чи gRPC. Невідоме значення властивості -> виняток -> застосунок не стартує.
 */
@Configuration
@EnableConfigurationProperties(AnalyticsClientProperties.class)
public class AnalyticsClientConfig {

    private static final Logger log = LoggerFactory.getLogger(AnalyticsClientConfig.class);

    @Bean
    public AnalyticsPorts analyticsPorts(AnalyticsClientProperties props) {
        AdapterType type = AdapterType.parse(props.getClient());
        return switch (type) {
            case HTTP -> {
                log.info("Analytics adapter: HTTP -> {} (connect-timeout={}, read-timeout={})", props.getHttp().getBaseUrl(),
                        props.getHttp().getConnectTimeout(), props.getHttp().getReadTimeout());
                yield HttpAnalyticsAdapter.create(props.getHttp().getBaseUrl(),
                        props.getHttp().getConnectTimeout(), props.getHttp().getReadTimeout());
            }
            case GRPC -> {
                log.info("Analytics adapter: gRPC -> {} (deadline={})", props.getGrpc().getTarget(), props.getGrpc().getDeadline());
                yield GrpcAnalyticsAdapter.create(props.getGrpc().getTarget(), props.getGrpc().getDeadline());
            }
        };
    }
}
