package com.vagcv.garage.integration.http;

import com.vagcv.common.dto.MarketPriceDto;
import com.vagcv.common.dto.PartStockDto;
import com.vagcv.common.dto.VinHistoryDto;
import com.vagcv.garage.exception.RemoteNotFoundException;
import com.vagcv.garage.exception.RemoteUnavailableException;
import com.vagcv.garage.integration.AnalyticsPorts;
import java.time.Duration;
import java.util.function.Supplier;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.support.RestClientAdapter;
import org.springframework.web.service.invoker.HttpServiceProxyFactory;

/**
 * HTTP-адаптер портів. Єдине місце, де зустрічаються типи Spring HTTP-клієнта:
 * 404 -> RemoteNotFoundException; усе інше (з'єднання, тайм-аут, 5xx, інші 4xx) -> RemoteUnavailableException.
 */
public class HttpAnalyticsAdapter implements AnalyticsPorts {

    private final AnalyticsHttpApi api;

    HttpAnalyticsAdapter(AnalyticsHttpApi api) {
        this.api = api;
    }

    /** Тайм-аути задаються ЯВНО (з конфігурації), а не покладаються на значення за замовчуванням. */
    public static HttpAnalyticsAdapter create(String baseUrl, Duration connectTimeout, Duration readTimeout) {
        requirePositive(connectTimeout, "connect-timeout");
        requirePositive(readTimeout, "read-timeout");
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout((int) connectTimeout.toMillis());
        factory.setReadTimeout((int) readTimeout.toMillis());
        RestClient restClient = RestClient.builder().baseUrl(baseUrl).requestFactory(factory).build();
        AnalyticsHttpApi api = HttpServiceProxyFactory.builderFor(RestClientAdapter.create(restClient))
                .build().createClient(AnalyticsHttpApi.class);
        return new HttpAnalyticsAdapter(api);
    }

    @Override
    public MarketPriceDto findPrice(String brand, String model, int year) {
        return call(() -> api.marketPrice(brand, model, year), "market price for " + brand + " " + model);
    }

    @Override
    public VinHistoryDto findHistory(String vin) {
        return call(() -> api.vinHistory(vin), "VIN history " + vin);
    }

    @Override
    public PartStockDto findStock(String partNumber) {
        return call(() -> api.partStock(partNumber), "part " + partNumber);
    }

    private <T> T call(Supplier<T> request, String what) {
        T result;
        try {
            result = request.get();
        } catch (HttpClientErrorException.NotFound e) {
            throw new RemoteNotFoundException("analytics-service has no " + what);
        } catch (RestClientException e) {
            throw new RemoteUnavailableException("analytics-service (HTTP) unavailable while requesting " + what, e);
        }
        if (result == null) {
            throw new RemoteUnavailableException("analytics-service (HTTP) returned an empty response for " + what);
        }
        return result;
    }

    private static void requirePositive(Duration d, String name) {
        if (d == null || d.isZero() || d.isNegative()) {
            throw new IllegalArgumentException("integration.analytics.http." + name + " must be positive");
        }
    }
}
