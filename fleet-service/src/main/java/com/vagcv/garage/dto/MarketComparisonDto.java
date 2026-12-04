package com.vagcv.garage.dto;

import java.math.BigDecimal;

/** Порівняння цільової ціни продажу авто з ринковою ціною (дані ринку - від analytics-service). */
public record MarketComparisonDto(Long vehicleId,
                                  String brand,
                                  String model,
                                  BigDecimal targetResalePrice,
                                  BigDecimal marketPrice,
                                  BigDecimal difference) {
}
