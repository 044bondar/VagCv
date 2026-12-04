package com.vagcv.garage.batch;

import java.math.BigDecimal;

/** Один розібраний рядок CSV. lineNumber - номер рядка у файлі (заголовок = 1), для логів пропусків. */
public record VehicleCsvRow(
        int lineNumber,
        String vin,
        String brand,
        String model,
        int manufactureYear,
        int mileageKm,
        BigDecimal purchasePrice,
        BigDecimal targetResalePrice) {
}
