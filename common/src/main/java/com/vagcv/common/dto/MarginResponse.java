package com.vagcv.common.dto;

import java.math.BigDecimal;

/** Результат розрахунку: повна собівартість, прибуток і рентабельність у відсотках. */
public record MarginResponse(BigDecimal totalCost, BigDecimal profit, BigDecimal roiPercent) {
}
