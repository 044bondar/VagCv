package com.vagcv.analytics;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.vagcv.common.dto.MarginRequest;
import com.vagcv.common.dto.MarginResponse;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class MarginCalculatorTest {

    private final MarginCalculator calculator = new MarginCalculator();

    @Test
    void calculatesCostProfitAndRoi() {
        MarginResponse r = calculator.calculate(
                new MarginRequest(new BigDecimal("5200"), new BigDecimal("600"), new BigDecimal("6900")));

        assertThat(r.totalCost()).isEqualByComparingTo("5800");
        assertThat(r.profit()).isEqualByComparingTo("1100");
        assertThat(r.roiPercent()).isEqualByComparingTo("18.97");
    }

    @Test
    void lossMakingDealGivesNegativeProfit() {
        MarginResponse r = calculator.calculate(
                new MarginRequest(new BigDecimal("5000"), new BigDecimal("1000"), new BigDecimal("5500")));

        assertThat(r.profit()).isEqualByComparingTo("-500");
    }

    @Test
    void missingFieldIsRejected() {
        assertThatThrownBy(() -> calculator.calculate(new MarginRequest(null, BigDecimal.ONE, BigDecimal.TEN)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("purchasePrice");
    }
}
