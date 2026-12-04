package com.vagcv.analytics;

import com.vagcv.common.dto.MarketPriceDto;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import org.springframework.stereotype.Service;

/**
 * Дані, якими ВОЛОДІЄ analytics-service: еталонні ринкові ціни (для 2015 року випуску).
 * Ціна для іншого року: +4% за кожен рік новіше / -4% за кожен рік старіше, але не менше 30% еталона.
 */
@Service
public class MarketCatalog {

    static final int REFERENCE_YEAR = 2015;

    private static final Map<String, BigDecimal> REFERENCE_PRICES = Map.of(
            "volkswagen|golf", new BigDecimal("6200"),
            "volkswagen|passat", new BigDecimal("7000"),
            "audi|a4", new BigDecimal("8200"),
            "skoda|octavia", new BigDecimal("5600"),
            "bmw|320", new BigDecimal("9000"));

    public Optional<MarketPriceDto> find(String brand, String model, int year) {
        if (brand == null || brand.isBlank() || model == null || model.isBlank()) {
            throw new IllegalArgumentException("brand and model are required");
        }
        if (year < 1980 || year > 2100) {
            throw new IllegalArgumentException("year must be between 1980 and 2100");
        }
        BigDecimal reference = REFERENCE_PRICES.get(key(brand, model));
        if (reference == null) {
            return Optional.empty();
        }
        BigDecimal factor = BigDecimal.ONE.add(new BigDecimal("0.04").multiply(BigDecimal.valueOf(year - REFERENCE_YEAR)));
        factor = factor.max(new BigDecimal("0.30"));
        BigDecimal price = reference.multiply(factor).setScale(2, RoundingMode.HALF_UP);
        return Optional.of(new MarketPriceDto(brand, model, year, price));
    }

    private static String key(String brand, String model) {
        return brand.trim().toLowerCase(Locale.ROOT) + "|" + model.trim().toLowerCase(Locale.ROOT);
    }
}
