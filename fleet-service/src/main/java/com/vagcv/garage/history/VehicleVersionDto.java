package com.vagcv.garage.history;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

/** Рядок vehicle_versions - версія авто, яку записав ТРИГЕР БД (бонус ЛР 11). */
public record VehicleVersionDto(
        long vehicleId,
        int versionNo,
        String operation,          // I - insert, U - update, D - delete
        OffsetDateTime validFrom,
        String changedBy,          // з колонки updated_by (застосунок); для ручного SQL - не гарантовано
        String dbUser,             // користувач БД, який виконав зміну (current_user)
        String vin,
        String brand,
        String model,
        int manufactureYear,
        int mileageKm,
        BigDecimal purchasePrice,
        BigDecimal targetResalePrice,
        String status) {
}
