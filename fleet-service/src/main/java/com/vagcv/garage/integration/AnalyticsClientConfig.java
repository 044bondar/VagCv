package com.vagcv.garage.integration;

import com.vagcv.garage.integration.grpc.GrpcAnalyticsAdapter;
import com.vagcv.garage.integration.http.HttpAnalyticsAdapter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Єдине місце вибору адаптера. Решта коду залежить лише від портів (MarketPriceLookup, VinHistoryLookup,
 * PartsStockLookup) і не знає, HTTP це чи gRPC. Невідоме значення властивості -> виняток -> застосунок не стартує.
 *
 * ЛР 10: цей бін - «сирий» адаптер без захисту. Решта програми отримує не його, а декоратор
 * {@link com.vagcv.garage.integration.resilience.ResilientAnalyticsPorts} (він позначений @Primary і огортає цей бін).
 */
@Configuration
@EnableConfigurationProperties(AnalyticsClientProperties.class)
public class AnalyticsClientConfig {

    /** Ім'я «сирого» адаптера (без resilience): його вводить лише декоратор. */
    public static final String RAW_PORTS_BEAN = "rawAnalyticsPorts";

    private static final Logger log = LoggerFactory.getLogger(AnalyticsClientConfig.class);

    @Bean(name = RAW_PORTS_BEAN)
    @Qualifier(RAW_PORTS_BEAN)
    public AnalyticsPorts rawAnalyticsPorts(AnalyticsClientProperties props) {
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
