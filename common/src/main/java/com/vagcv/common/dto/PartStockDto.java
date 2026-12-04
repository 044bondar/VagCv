package com.vagcv.common.dto;

import java.math.BigDecimal;

/** Залишок запчастини на складі. */
public record PartStockDto(String partNumber, String name, int quantity, BigDecimal unitPrice) {
}
