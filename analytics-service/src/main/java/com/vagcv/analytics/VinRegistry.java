package com.vagcv.analytics;

import com.vagcv.common.dto.VinHistoryDto;
import java.util.Map;
import java.util.Optional;
import org.springframework.stereotype.Service;

/** Реєстр історії авто за VIN (дані належать analytics-service). */
@Service
public class VinRegistry {

    private static final Map<String, VinHistoryDto> RECORDS = Map.of(
            "WVWZZZ1KZAW123456", new VinHistoryDto("WVWZZZ1KZAW123456", 1, 3, false),
            "WAUZZZ8K9BA654321", new VinHistoryDto("WAUZZZ8K9BA654321", 0, 2, false),
            "TMBJJ7NE0H0112233", new VinHistoryDto("TMBJJ7NE0H0112233", 2, 4, true));

    public Optional<VinHistoryDto> find(String vin) {
        if (vin == null || vin.isBlank()) {
            throw new IllegalArgumentException("vin is required");
        }
        return Optional.ofNullable(RECORDS.get(vin.trim().toUpperCase()));
    }
}
