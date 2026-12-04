package com.vagcv.garage.reporting;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.vagcv.garage.domain.Vehicle;
import java.util.ArrayList;
import java.util.List;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;

/** Справжній рендер: реальні шаблони, шрифти й openhtmltopdf; текст читаємо назад із PDF. */
class PdfRendererTest {

    private final PdfRenderer renderer = ReportTestSupport.realRenderer();
    private final ReportViewFactory views = ReportTestSupport.viewFactory(500);

    private static String text(byte[] pdf) throws Exception {
        try (PDDocument doc = Loader.loadPDF(pdf)) {
            return new PDFTextStripper().getText(doc);
        }
    }

    private static int pages(byte[] pdf) throws Exception {
        try (PDDocument doc = Loader.loadPDF(pdf)) {
            return doc.getNumberOfPages();
        }
    }

    @Test
    void invoiceIsValidPdfWithReadableUkrainian() throws Exception {
        Vehicle v = ReportTestSupport.vehicle(1, "Škoda", "Октавія", 250_000, "10000");
        byte[] pdf = renderer.render("invoice.ftlh", views.invoice(v, "INV-2026-000007", ReportTestSupport.NOW, "admin_user"));

        assertThat(new String(pdf, 0, 5)).isEqualTo("%PDF-");
        String t = text(pdf);
        assertThat(t).contains("INV-2026-000007").contains("Передпродажна підготовка").contains("Октавія");
    }

    @Test
    void htmlSpecialCharsInDataAreEscaped() throws Exception {
        Vehicle v = ReportTestSupport.vehicle(2, "A&B <i>", "M\"1", 1000, "5000");
        byte[] pdf = renderer.render("vehicle-card.ftlh", views.card(v, ReportTestSupport.NOW, "admin_user"));
        assertThat(text(pdf)).contains("A&B <i>");
    }

    @Test
    void longReportHasSeveralPagesAndPageNumbers() throws Exception {
        List<Vehicle> list = new ArrayList<>();
        for (int i = 1; i <= 120; i++) {
            list.add(ReportTestSupport.vehicle(i, "Audi", "A4 №" + i, 100_000 + i, "9000"));
        }
        byte[] pdf = renderer.render("fleet-report.ftlh", views.fleetReport(list, null, ReportTestSupport.NOW, "admin_user"));

        assertThat(pages(pdf)).isGreaterThan(1);
        String t = text(pdf);
        assertThat(t).contains("Сторінка 2");
        assertThat(t.split("VIN", -1).length - 1).isGreaterThanOrEqualTo(pages(pdf));   // шапка таблиці на кожній сторінці
    }

    @Test
    void missingVariableInTemplateFailsInsteadOfPartialDocument() {
        var cfg = ReportTestSupport.stringTemplates("broken.ftlh", "<html><body><p>${view.doesNotExist}</p></body></html>");
        PdfRenderer broken = new PdfRenderer(cfg, new PdfFonts());
        Vehicle v = ReportTestSupport.vehicle(1, "Audi", "A4", 1, "1000");
        assertThatThrownBy(() -> broken.render("broken.ftlh", views.card(v, ReportTestSupport.NOW, "x")))
                .isInstanceOf(ReportRenderException.class);
    }

    @Test
    void malformedMarkupFailsInsteadOfPartialDocument() {
        var cfg = ReportTestSupport.stringTemplates("bad.ftlh", "<html><body><p>unclosed");
        PdfRenderer broken = new PdfRenderer(cfg, new PdfFonts());
        assertThatThrownBy(() -> broken.render("bad.ftlh", "x")).isInstanceOf(ReportRenderException.class);
    }

    @Test
    void unknownTemplateFails() {
        assertThatThrownBy(() -> renderer.render("no-such.ftlh", "x")).isInstanceOf(ReportRenderException.class);
    }
}
