package com.vagcv.analytics;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

/** Перевіряє: за замовчуванням gRPC-сервера немає; з властивістю - стартує й зупиняється разом із контекстом. */
class GrpcServerLifecycleTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withBean(MarketCatalog.class)
            .withBean(VinRegistry.class)
            .withBean(PartsInventory.class)
            .withBean(AnalyticsGrpcService.class)
            .withUserConfiguration(GrpcServerLifecycle.class);

    @Test
    void disabledByDefault() {
        runner.run(ctx -> assertThat(ctx).doesNotHaveBean(GrpcServerLifecycle.class));
    }

    @Test
    void explicitlyDisabled() {
        runner.withPropertyValues("analytics.grpc.enabled=false")
                .run(ctx -> assertThat(ctx).doesNotHaveBean(GrpcServerLifecycle.class));
    }

    @Test
    void startsWithApplicationAndStopsWithIt() {
        GrpcServerLifecycle[] holder = new GrpcServerLifecycle[1];
        runner.withPropertyValues("analytics.grpc.enabled=true", "analytics.grpc.port=0")
                .run(ctx -> {
                    holder[0] = ctx.getBean(GrpcServerLifecycle.class);
                    assertThat(holder[0].isRunning()).isTrue();
                    assertThat(holder[0].getPort()).isPositive();
                });
        // після закриття контексту сервер зупинено
        assertThat(holder[0].isRunning()).isFalse();
    }
}
