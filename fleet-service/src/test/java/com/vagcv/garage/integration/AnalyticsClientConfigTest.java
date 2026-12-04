package com.vagcv.garage.integration;

import static org.assertj.core.api.Assertions.assertThat;

import com.vagcv.garage.integration.grpc.GrpcAnalyticsAdapter;
import com.vagcv.garage.integration.http.HttpAnalyticsAdapter;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

/** Вибір адаптера властивістю; невідоме значення зупиняє старт (а не обирає адаптер мовчки). */
class AnalyticsClientConfigTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withUserConfiguration(AnalyticsClientConfig.class);

    @Test
    void httpIsTheDefault() {
        runner.run(ctx -> assertThat(ctx.getBean(AnalyticsPorts.class)).isInstanceOf(HttpAnalyticsAdapter.class));
    }

    @Test
    void grpcIsSelectedByProperty() {
        runner.withPropertyValues("integration.analytics.client=grpc")
                .run(ctx -> assertThat(ctx.getBean(AnalyticsPorts.class)).isInstanceOf(GrpcAnalyticsAdapter.class));
    }

    @Test
    void valueIsCaseInsensitive() {
        runner.withPropertyValues("integration.analytics.client=GRPC")
                .run(ctx -> assertThat(ctx.getBean(AnalyticsPorts.class)).isInstanceOf(GrpcAnalyticsAdapter.class));
    }

    @Test
    void unknownValueStopsStartup() {
        runner.withPropertyValues("integration.analytics.client=soap").run(ctx -> {
            assertThat(ctx).hasFailed();
            assertThat(ctx.getStartupFailure()).rootCause().hasMessageContaining("allowed values: http, grpc");
        });
    }

    @Test
    void zeroTimeoutStopsStartup() {
        runner.withPropertyValues("integration.analytics.http.read-timeout=0s")
                .run(ctx -> assertThat(ctx).hasFailed());
    }

    @Test
    void allThreePortsResolveToTheSameAdapter() {
        runner.run(ctx -> {
            Object adapter = ctx.getBean(AnalyticsPorts.class);
            assertThat(ctx.getBean(MarketPriceLookup.class)).isSameAs(adapter);
            assertThat(ctx.getBean(VinHistoryLookup.class)).isSameAs(adapter);
            assertThat(ctx.getBean(PartsStockLookup.class)).isSameAs(adapter);
        });
    }
}
