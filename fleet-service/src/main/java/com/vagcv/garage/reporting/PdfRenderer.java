package com.vagcv.garage.reporting;

import com.openhtmltopdf.pdfboxout.PdfRendererBuilder;
import freemarker.template.Configuration;
import freemarker.template.TemplateException;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.StringWriter;
import java.util.Map;
import org.springframework.stereotype.Component;

/**
 * FreeMarker-шаблон -> XHTML -> PDF.
 *
 * Гарантія "нема напівпорожнього документа": і HTML, і PDF будуються ПОВНІСТЮ в пам'яті; метод повертає
 * байти лише після успіху обох кроків. Будь-який збій (немає змінної в шаблоні, зламана розмітка, помилка
 * рендерера) -> ReportRenderException, і контролер ще не почав писати відповідь, тож клієнт отримує 500, а не файл.
 */
@Component
public class PdfRenderer {

    private final Configuration freemarker;
    private final PdfFonts fonts;

    public PdfRenderer(Configuration reportingFreeMarker, PdfFonts fonts) {
        this.freemarker = reportingFreeMarker;
        this.fonts = fonts;
    }

    public byte[] render(String template, Object view) {
        String xhtml = renderHtml(template, view);
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            PdfRendererBuilder builder = new PdfRendererBuilder();
            builder.useFastMode();
            fonts.register(builder);
            builder.withHtmlContent(xhtml, null);
            builder.toStream(out);
            builder.run();
            byte[] pdf = out.toByteArray();
            if (pdf.length == 0) {
                throw new ReportRenderException("PDF renderer produced an empty document for template '" + template + "'");
            }
            return pdf;
        } catch (ReportRenderException e) {
            throw e;
        } catch (IOException | RuntimeException e) {
            throw new ReportRenderException("PDF rendering of template '" + template + "' failed: " + e.getMessage(), e);
        }
    }

    String renderHtml(String template, Object view) {
        try (StringWriter writer = new StringWriter()) {
            freemarker.getTemplate(template).process(Map.of("view", view), writer);
            return writer.toString();
        } catch (IOException | TemplateException e) {
            throw new ReportRenderException("Template '" + template + "' failed: " + e.getMessage(), e);
        }
    }
}
