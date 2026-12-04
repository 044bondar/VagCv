package com.vagcv.garage.integration.resilience;

import com.vagcv.common.dto.MarketPriceDto;
import com.vagcv.common.dto.PartStockDto;
import com.vagcv.common.dto.VinHistoryDto;
import com.vagcv.garage.exception.CircuitOpenException;
import com.vagcv.garage.integration.AnalyticsClientConfig;
import com.vagcv.garage.integration.AnalyticsPorts;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

/**
 * ДЕКОРАТОР портів: реалізує той самий інтерфейс, що й справжній адаптер (HTTP або gRPC), огортає його
 * і додає Retry та Circuit Breaker. Контролери й сервіси залежать від портів і про Resilience4j нічого не знають;
 * це перевіряє NoResilienceTypesLeakTest.
 *
 * Порядок аспектів Resilience4j: Retry( CircuitBreaker( виклик ) ).
 *  - кожна спроба проходить через вимикач і враховується в його статистиці;
 *  - коли вимикач розмикається, наступна спроба відхиляється (CallNotPermittedException),
 *    fallback перетворює це на CircuitOpenException, а Retry його не повторює.
 *
 * Усі числа (спроби, паузи, вікно, поріг, час у розімкненому стані, пробні запити) - у application.yml
 * (resilience4j.retry.instances.analytics / resilience4j.circuitbreaker.instances.analytics).
 * "Не знайдено" (RemoteNotFoundException) не повторюється і не вважається збоєм (див. YAML).
 */
@Component
@Primary
public class ResilientAnalyticsPorts implements AnalyticsPorts {

    /** Ім'я екземпляра Retry і CircuitBreaker у конфігурації. Один на весь сервіс B: він або доступний, або ні. */
    public static final String INSTANCE = "analytics";

    private final AnalyticsPorts delegate;

    public ResilientAnalyticsPorts(@Qualifier(AnalyticsClientConfig.RAW_PORTS_BEAN) AnalyticsPorts delegate) {
        this.delegate = delegate;
    }

    @Override
    @Retry(name = INSTANCE)
    @CircuitBreaker(name = INSTANCE, fallbackMethod = "marketPriceRejected")
    public MarketPriceDto findPrice(String brand, String model, int year) {
        return delegate.findPrice(brand, model, year);
    }

    @Override
    @Retry(name = INSTANCE)
    @CircuitBreaker(name = INSTANCE, fallbackMethod = "vinHistoryRejected")
    public VinHistoryDto findHistory(String vin) {
        return delegate.findHistory(vin);
    }

    @Override
    @Retry(name = INSTANCE)
    @CircuitBreaker(name = INSTANCE, fallbackMethod = "partStockRejected")
    public PartStockDto findStock(String partNumber) {
        return delegate.findStock(partNumber);
    }

    // ---- Fallback: спрацьовує ЛИШЕ для CallNotPermittedException (вимикач розімкнений); інші винятки проходять як є ----

    public MarketPriceDto marketPriceRejected(String brand, String model, int year, CallNotPermittedException e) {
        throw rejected("market price", e);
    }

    public VinHistoryDto vinHistoryRejected(String vin, CallNotPermittedException e) {
        throw rejected("VIN history", e);
    }

    public PartStockDto partStockRejected(String partNumber, CallNotPermittedException e) {
        throw rejected("part stock", e);
    }

    private static CircuitOpenException rejected(String what, CallNotPermittedException cause) {
        return new CircuitOpenException("analytics-service is temporarily unavailable: circuit breaker '" + INSTANCE
                + "' is OPEN, the " + what + " request was rejected without calling the service. Please try again later.",
                cause);
    }
}
