package com.vagcv.garage.reporting;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class InvoiceCalculatorTest {

    private final InvoiceCalculator calc = new InvoiceCalculator(ReportTestSupport.props(200));

    @Test
    void lowMileage_noDiscount_vatOnTop() {
        InvoiceAmounts a = calc.calculate(new BigDecimal("10000"), 150_000);
        assertThat(a.subtotal()).isEqualByComparingTo("10150.00");
        assertThat(a.hasDiscount()).isFalse();
        assertThat(a.net()).isEqualByComparingTo("10150.00");
        assertThat(a.vat()).isEqualByComparingTo("2030.00");
        assertThat(a.total()).isEqualByComparingTo("12180.00");
    }

    @Test
    void highMileage_discountOnCarPriceOnly() {
        InvoiceAmounts a = calc.calculate(new BigDecimal("10000"), 200_000);   // рівно поріг - знижка діє
        assertThat(a.discount()).isEqualByComparingTo("300.00");
        assertThat(a.net()).isEqualByComparingTo("9850.00");
        assertThat(a.vat()).isEqualByComparingTo("1970.00");
        assertThat(a.total()).isEqualByComparingTo("11820.00");
    }

    @Test
    void justBelowThreshold_noDiscount() {
        assertThat(calc.calculate(new BigDecimal("10000"), 199_999).hasDiscount()).isFalse();
    }

    @Test
    void roundsToCents_andTotalAddsUp() {
        InvoiceAmounts a = calc.calculate(new BigDecimal("3333.33"), 250_000);
        assertThat(a.total()).isEqualByComparingTo(a.net().add(a.vat()));
        assertThat(a.total().scale()).isEqualTo(2);
    }
}
