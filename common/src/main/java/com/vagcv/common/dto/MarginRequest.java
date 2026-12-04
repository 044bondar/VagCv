package com.vagcv.common.dto;

import java.math.BigDecimal;

/** Вхід для розрахунку маржинальності угоди (спільний контракт сервісів). */
public record MarginRequest(BigDecimal purchasePrice, BigDecimal repairCost, BigDecimal targetResalePrice) {
}
