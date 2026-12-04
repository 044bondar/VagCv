package com.vagcv.analytics;

import com.vagcv.common.dto.PartStockDto;
import java.math.BigDecimal;
import java.util.Map;
import java.util.Optional;
import org.springframework.stereotype.Service;

/** Склад запчастин (дані належать analytics-service). */
@Service
public class PartsInventory {

    private static final Map<String, PartStockDto> STOCK = Map.of(
            "BRK-001", new PartStockDto("BRK-001", "Brake pads set", 12, new BigDecimal("45.50")),
            "OIL-5W30", new PartStockDto("OIL-5W30", "Engine oil 5W-30 4L", 30, new BigDecimal("32.00")),
            "FLT-AIR-GOLF", new PartStockDto("FLT-AIR-GOLF", "Air filter VW Golf", 0, new BigDecimal("14.90")),
            "BAT-60AH", new PartStockDto("BAT-60AH", "Battery 60Ah", 5, new BigDecimal("89.00")));

    public Optional<PartStockDto> find(String partNumber) {
        if (partNumber == null || partNumber.isBlank()) {
            throw new IllegalArgumentException("partNumber is required");
        }
        return Optional.ofNullable(STOCK.get(partNumber.trim().toUpperCase()));
    }
}
