package com.vagcv.garage.reporting;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import java.math.BigDecimal;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/** garage.reporting.* з application.yml: усі числа й налаштування документів - тут, не в коді. */
@Validated
@ConfigurationProperties("garage.reporting")
public record ReportingProperties(
        @DefaultValue("VAG.CV Garage") @NotBlank String companyName,
        /* Часова зона, в якій друкуються дати (обчислення - у Java, не в шаблоні). */
        @DefaultValue("Europe/Kyiv") @NotBlank String zone,
        @DefaultValue("USD") @NotBlank String currency,
        /* Ліміт рядків PDF-звіту; більше - зрозуміла помилка 422 замість "зависання" сервісу. */
        @DefaultValue("200") @Min(1) int maxReportRows,
        /* Роздільник у CSV: ";" відкривається в Excel з українськими регіональними налаштуваннями. */
        @DefaultValue(";") @NotBlank String csvDelimiter,
        /* Рахунок: фіксована плата за передпродажну підготовку. */
        @DefaultValue("150.00") BigDecimal prepFee,
        /* Рахунок: пробіг, починаючи з якого діє знижка, і її розмір у відсотках від ціни авто. */
        @DefaultValue("200000") @Min(0) int discountMileageKm,
        @DefaultValue("3") BigDecimal discountPercent,
        /* Рахунок: ПДВ у відсотках. */
        @DefaultValue("20") BigDecimal vatPercent) {
}
