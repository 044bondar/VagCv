package com.vagcv.garage.reporting;

import com.openhtmltopdf.extend.FSSupplier;
import com.openhtmltopdf.outputdevice.helper.BaseRendererBuilder.FontStyle;
import com.openhtmltopdf.pdfboxout.PdfRendererBuilder;
import java.awt.Font;
import java.awt.FontFormatException;
import java.io.IOException;
import java.io.InputStream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Шрифт для PDF. Вбудований DejaVu Sans (вільна ліцензія, текст у fonts/DEJAVU-LICENSE.txt): має кирилицю.
 *
 * Перевірка НА СТАРТІ: конструктор bean-а читає обидва файли й переконується, що в них є всі літери
 * українського алфавіту (включно з Ґ Є І Ї). Немає файлу або шрифт без кирилиці - застосунок не стартує
 * з чітким повідомленням, а не віддає PDF із порожніми квадратиками.
 */
@Component
public class PdfFonts {

    public static final String FAMILY = "DejaVu Sans";
    public static final String REGULAR = "/fonts/DejaVuSans.ttf";
    public static final String BOLD = "/fonts/DejaVuSans-Bold.ttf";

    static final String UKRAINIAN_ALPHABET =
            "АБВГҐДЕЄЖЗИІЇЙКЛМНОПРСТУФХЦЧШЩЬЮЯабвгґдеєжзиіїйклмнопрстуфхцчшщьюя";

    private static final Logger log = LoggerFactory.getLogger(PdfFonts.class);

    public PdfFonts() {
        verify(REGULAR);
        verify(BOLD);
        log.info("PDF fonts verified: {} (regular + bold) contain the full Ukrainian alphabet", FAMILY);
    }

    /** Кидає IllegalStateException, якщо файл відсутній, зіпсований або в ньому немає українських літер. */
    public static void verify(String resource) {
        try (InputStream in = PdfFonts.class.getResourceAsStream(resource)) {
            if (in == null) {
                throw new IllegalStateException("PDF font not found on classpath: " + resource
                        + " (put the .ttf file into src/main/resources/fonts)");
            }
            Font font = Font.createFont(Font.TRUETYPE_FONT, in);
            StringBuilder missing = new StringBuilder();
            for (char c : UKRAINIAN_ALPHABET.toCharArray()) {
                if (!font.canDisplay(c)) {
                    missing.append(c);
                }
            }
            if (missing.length() > 0) {
                throw new IllegalStateException("PDF font " + resource + " has no glyphs for: " + missing);
            }
        } catch (IOException | FontFormatException e) {
            throw new IllegalStateException("PDF font " + resource + " cannot be read: " + e.getMessage(), e);
        }
    }

    /** Реєструє шрифт у рендерері; вбудовується підмножина лише використаних гліфів (subset). */
    public void register(PdfRendererBuilder builder) {
        builder.useFont(supplier(REGULAR), FAMILY, 400, FontStyle.NORMAL, true);
        builder.useFont(supplier(BOLD), FAMILY, 700, FontStyle.NORMAL, true);
    }

    private static FSSupplier<InputStream> supplier(String resource) {
        return () -> PdfFonts.class.getResourceAsStream(resource);
    }
}
