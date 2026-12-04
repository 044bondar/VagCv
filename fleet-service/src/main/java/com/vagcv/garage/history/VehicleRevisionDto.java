package com.vagcv.garage.history;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * Одна версія авто з історії Envers: хто, коли, що за операція (ADD/MOD/DEL), стан полів на той момент
 * та список полів, що змінилися відносно попередньої версії.
 */
public record VehicleRevisionDto(
        long revision,
        String operation,
        Instant changedAt,
        String changedBy,
        List<String> changedFields,
        String vin,
        String brand,
        String model,
        Integer manufactureYear,
        Integer mileageKm,
        BigDecimal purchasePrice,
        BigDecimal targetResalePrice,
        String status) {
}
