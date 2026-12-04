package com.vagcv.garage.integration.resilience;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;

import com.vagcv.common.dto.MarketPriceDto;
import com.vagcv.common.dto.PartStockDto;
import com.vagcv.common.dto.VinHistoryDto;
import com.vagcv.garage.exception.CircuitOpenException;
import com.vagcv.garage.exception.RemoteNotFoundException;
import com.vagcv.garage.exception.RemoteUnavailableException;
import com.vagcv.garage.integration.AnalyticsClientConfig;
import com.vagcv.garage.integration.AnalyticsPorts;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.springboot3.circuitbreaker.autoconfigure.CircuitBreakerAutoConfiguration;
import io.github.resilience4j.springboot3.retry.autoconfigure.RetryAutoConfiguration;
import java.math.BigDecimal;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.autoconfigure.aop.AopAutoConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

/**
 * Перевірка декоратора у справжньому Spring-контексті з AOP: анотації Resilience4j реально працюють,
 * а "сервіс B" - керований заглушковий адаптер. Числа тут малі (мілісекунди), щоб тест був швидким.
 */
class ResilientAnalyticsPortsTest {

    /** Заглушка сервісу B: рахує виклики й за командою падає. */
    static class FlakyPorts implements AnalyticsPorts {
        final AtomicInteger calls = new AtomicInteger();
        private volatile int failuresLeft;
        private volatile RuntimeException failure;

        void failTimes(int times, RuntimeException e) {
            this.failuresLeft = times;
            this.failure = e;
        }

        void failAlways(RuntimeException e) {
            failTimes(Integer.MAX_VALUE, e);
        }

        void recover() {
            this.failuresLeft = 0;
        }

        private void enter() {
            calls.incrementAndGet();
            if (failuresLeft > 0) {
                failuresLeft--;
                throw failure;
            }
        }

        @Override
        public MarketPriceDto findPrice(String brand, String model, int year) {
            enter();
            return new MarketPriceDto(brand, model, year, new BigDecimal("5000.00"));
        }

        @Override
        public VinHistoryDto findHistory(String vin) {
            enter();
            return new VinHistoryDto(vin, 0, 1, false);
        }

        @Override
        public PartStockDto findStock(String partNumber) {
            enter();
            return new PartStockDto(partNumber, "Part", 5, new BigDecimal("10.00"));
        }
    }

    @Configuration
    @Import({ResilientAnalyticsPorts.class, ResilienceLoggingConfig.class})
    static class Cfg {
        @Bean(name = AnalyticsClientConfig.RAW_PORTS_BEAN)
        @Qualifier(AnalyticsClientConfig.RAW_PORTS_BEAN)
        FlakyPorts rawAnalyticsPorts() {
            return new FlakyPorts();
        }
    }

    private static ApplicationContextRunner runner(String openStateDuration) {
        return new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(AopAutoConfiguration.class, RetryAutoConfiguration.class,
                        CircuitBreakerAutoConfiguration.class))
                .withUserConfiguration(Cfg.class)
                .withPropertyValues(
                        "resilience4j.retry.instances.analytics.max-attempts=3",
                        "resilience4j.retry.instances.analytics.wait-duration=5ms",
                        "resilience4j.retry.instances.analytics.retry-exceptions[0]=" + RemoteUnavailableException.class.getName(),
                        "resilience4j.retry.instances.analytics.ignore-exceptions[0]=" + RemoteNotFoundException.class.getName(),
                        "resilience4j.retry.instances.analytics.ignore-exceptions[1]=" + CircuitOpenException.class.getName(),
                        "resilience4j.circuitbreaker.instances.analytics.sliding-window-type=COUNT_BASED",
                        "resilience4j.circuitbreaker.instances.analytics.sliding-window-size=4",
                        "resilience4j.circuitbreaker.instances.analytics.minimum-number-of-calls=4",
                        "resilience4j.circuitbreaker.instances.analytics.failure-rate-threshold=50",
                        "resilience4j.circuitbreaker.instances.analytics.wait-duration-in-open-state=" + openStateDuration,
                        "resilience4j.circuitbreaker.instances.analytics.permitted-number-of-calls-in-half-open-state=2",
                        "resilience4j.circuitbreaker.instances.analytics.automatic-transition-from-open-to-half-open-enabled=true",
                        "resilience4j.circuitbreaker.instances.analytics.record-exceptions[0]=" + RemoteUnavailableException.class.getName(),
                        "resilience4j.circuitbreaker.instances.analytics.ignore-exceptions[0]=" + RemoteNotFoundException.class.getName());
    }

    private static CircuitBreaker breaker(org.springframework.context.ApplicationContext ctx) {
        return ctx.getBean(CircuitBreakerRegistry.class).circuitBreaker(ResilientAnalyticsPorts.INSTANCE);
    }

    /** Два запити при недоступному B: перший вичерпує 3 спроби, у другому 4-й збій розмикає вимикач. */
    private static void openTheCircuit(ResilientAnalyticsPorts ports, FlakyPorts raw) {
        raw.failAlways(new RemoteUnavailableException("down"));
        assertThatThrownBy(() -> ports.findStock("A")).isInstanceOf(RemoteUnavailableException.class);
        assertThatThrownBy(() -> ports.findStock("A")).isInstanceOf(CircuitOpenException.class);
    }

    @Test
    void decoratorIsThePrimaryPortAndWrapsTheRawAdapter() {
        runner("5s").run(ctx -> {
            assertThat(ctx.getBean(AnalyticsPorts.class)).isInstanceOf(ResilientAnalyticsPorts.class);
            assertThat(ctx.getBean(ResilientAnalyticsPorts.class).findStock("A").quantity()).isEqualTo(5);
        });
    }

    @Test
    void transientFailureIsRetriedAndThenSucceeds() {
        runner("5s").run(ctx -> {
            FlakyPorts raw = ctx.getBean(FlakyPorts.class);
            raw.failTimes(2, new RemoteUnavailableException("blip"));

            PartStockDto result = ctx.getBean(ResilientAnalyticsPorts.class).findStock("A");

            assertThat(result.partNumber()).isEqualTo("A");
            assertThat(raw.calls.get()).isEqualTo(3);          // 2 невдалі + 1 успішна
        });
    }

    @Test
    void givesUpAfterMaxAttempts() {
        runner("5s").run(ctx -> {
            FlakyPorts raw = ctx.getBean(FlakyPorts.class);
            raw.failAlways(new RemoteUnavailableException("down"));

            assertThatThrownBy(() -> ctx.getBean(ResilientAnalyticsPorts.class).findHistory("VIN"))
                    .isInstanceOf(RemoteUnavailableException.class);
            assertThat(raw.calls.get()).isEqualTo(3);
        });
    }

    @Test
    void notFoundIsNeverRetried() {
        runner("5s").run(ctx -> {
            FlakyPorts raw = ctx.getBean(FlakyPorts.class);
            raw.failAlways(new RemoteNotFoundException("no such part"));

            assertThatThrownBy(() -> ctx.getBean(ResilientAnalyticsPorts.class).findStock("X"))
                    .isInstanceOf(RemoteNotFoundException.class);
            assertThat(raw.calls.get()).isEqualTo(1);
        });
    }

    @Test
    void notFoundIsNotCountedAsFailure() {
        runner("5s").run(ctx -> {
            ResilientAnalyticsPorts ports = ctx.getBean(ResilientAnalyticsPorts.class);
            FlakyPorts raw = ctx.getBean(FlakyPorts.class);
            raw.failAlways(new RemoteNotFoundException("no such part"));

            for (int i = 0; i < 10; i++) {
                assertThatThrownBy(() -> ports.findStock("X")).isInstanceOf(RemoteNotFoundException.class);
            }
            raw.recover();

            assertThat(breaker(ctx).getState()).isEqualTo(CircuitBreaker.State.CLOSED);
            assertThat(ports.findStock("A").quantity()).isEqualTo(5);
        });
    }

    @Test
    void openCircuitRejectsCallsWithoutReachingServiceB() {
        runner("5s").run(ctx -> {
            ResilientAnalyticsPorts ports = ctx.getBean(ResilientAnalyticsPorts.class);
            FlakyPorts raw = ctx.getBean(FlakyPorts.class);

            openTheCircuit(ports, raw);
            int callsWhenOpened = raw.calls.get();

            assertThat(breaker(ctx).getState()).isEqualTo(CircuitBreaker.State.OPEN);
            assertThatThrownBy(() -> ports.findPrice("VW", "Golf", 2012))
                    .isInstanceOf(CircuitOpenException.class)
                    .hasMessageContaining("OPEN");
            assertThatThrownBy(() -> ports.findHistory("VIN")).isInstanceOf(CircuitOpenException.class);
            assertThat(raw.calls.get()).as("відхилені виклики не доходять до сервісу B").isEqualTo(callsWhenOpened);
        });
    }

    @Test
    void circuitClosesAgainAfterTrialCallsSucceed() {
        runner("300ms").run(ctx -> {
            ResilientAnalyticsPorts ports = ctx.getBean(ResilientAnalyticsPorts.class);
            FlakyPorts raw = ctx.getBean(FlakyPorts.class);
            openTheCircuit(ports, raw);

            raw.recover();                                                   // сервіс B знову працює
            await().atMost(Duration.ofSeconds(3))
                    .until(() -> breaker(ctx).getState() == CircuitBreaker.State.HALF_OPEN);

            ports.findStock("A");                                            // 2 пробні запити
            ports.findStock("A");

            assertThat(breaker(ctx).getState()).isEqualTo(CircuitBreaker.State.CLOSED);
        });
    }
}
