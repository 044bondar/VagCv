package com.vagcv.common.dto;

import java.math.BigDecimal;

/** Ринкова ціна авто (відповідь analytics-service; однаковий вигляд для REST і gRPC-адаптера). */
public record MarketPriceDto(String brand, String model, int year, BigDecimal price) {
}
