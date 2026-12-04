package com.vagcv.garage.reporting;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class ReportFormatsTest {

    private final ReportFormats fmt = new ReportFormats(ReportTestSupport.props(200));

    @Test
    void numbersUseSpaceGroupingAndComma() {
        assertThat(fmt.number(new BigDecimal("1234567.5"))).isEqualTo("1 234 567,50");
        assertThat(fmt.money(new BigDecimal("10"))).isEqualTo("10,00 USD");
    }

    @Test
    void dateIsPrintedInConfiguredZone() {
        // 10:15 UTC у грудні = 12:15 за Києвом (UTC+2)
        assertThat(fmt.dateTime(ReportTestSupport.NOW)).contains("04.12.2026").contains("12:15");
    }

    @Test
    void nullsBecomeDash() {
        assertThat(fmt.dateTime((Instant) null)).isEqualTo("-");
        assertThat(fmt.number(null)).isEqualTo("-");
    }
}
