package com.vagcv.garage.reporting;

import com.vagcv.garage.domain.Vehicle;
import com.vagcv.garage.domain.VehicleStatus;
import freemarker.cache.StringTemplateLoader;
import java.math.BigDecimal;
import java.time.Instant;

/** Спільні заготовки для тестів звітів. */
final class ReportTestSupport {

    static final Instant NOW = Instant.parse("2026-12-04T10:15:30Z");

    private ReportTestSupport() {
    }

    static ReportingProperties props(int maxRows) {
        return new ReportingProperties("VAG.CV Garage", "Europe/Kyiv", "USD", maxRows, ";",
                new BigDecimal("150.00"), 200000, new BigDecimal("3"), new BigDecimal("20"));
    }

    static Vehicle vehicle(long id, String brand, String model, int mileage, String price) {
        Vehicle v = new Vehicle();
        v.setId(id);
        v.setVin(String.format("WVWZZZ1KZ6W%06d", id));
        v.setBrand(brand);
        v.setModel(model);
        v.setManufactureYear(2012);
        v.setMileageKm(mileage);
        v.setPurchasePrice(new BigDecimal(price).subtract(new BigDecimal("1000")));
        v.setTargetResalePrice(new BigDecimal(price));
        v.setStatus(VehicleStatus.READY_FOR_SALE);
        v.setCreatedAt(NOW);
        v.setCreatedBy("admin_user");
        v.setUpdatedAt(NOW);
        v.setUpdatedBy("admin_user");
        return v;
    }

    /** Справжні шаблони й шрифти з classpath. */
    static PdfRenderer realRenderer() {
        return new PdfRenderer(new ReportingConfig().reportingFreeMarker(), new PdfFonts());
    }

    static ReportViewFactory viewFactory(int maxRows) {
        ReportingProperties p = props(maxRows);
        return new ReportViewFactory(p, new ReportFormats(p), new InvoiceCalculator(p));
    }

    static freemarker.template.Configuration stringTemplates(String name, String source) {
        freemarker.template.Configuration cfg = new ReportingConfig().reportingFreeMarker();
        StringTemplateLoader loader = new StringTemplateLoader();
        loader.putTemplate(name, source);
        cfg.setTemplateLoader(loader);
        return cfg;
    }
}
