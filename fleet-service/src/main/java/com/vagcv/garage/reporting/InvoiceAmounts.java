package com.vagcv.garage.reporting;

import java.math.BigDecimal;

/** Усі суми рахунку (числа, а не рядки). Рахує {@link InvoiceCalculator}. */
public record InvoiceAmounts(
        BigDecimal carPrice,
        BigDecimal prepFee,
        BigDecimal subtotal,
        BigDecimal discountPercent,     // 0, якщо знижка не діє
        BigDecimal discount,
        BigDecimal net,
        BigDecimal vatPercent,
        BigDecimal vat,
        BigDecimal total) {

    public boolean hasDiscount() {
        return discount.signum() > 0;
    }
}
