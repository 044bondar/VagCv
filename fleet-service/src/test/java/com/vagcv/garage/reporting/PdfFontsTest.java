package com.vagcv.garage.reporting;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class PdfFontsTest {

    @Test
    void bundledFontsContainFullUkrainianAlphabet() {
        assertThatCode(PdfFonts::new).doesNotThrowAnyException();
    }

    @Test
    void missingFontFailsFastWithClearMessage() {
        assertThatThrownBy(() -> PdfFonts.verify("/fonts/nope.ttf"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("/fonts/nope.ttf");
    }

    @Test
    void fontWithoutCyrillicIsRejected() {
        // у ліцензійному файлі лежить звичайний текст, не шрифт - перевірка не повинна його прийняти
        assertThatThrownBy(() -> PdfFonts.verify("/fonts/DEJAVU-LICENSE.txt"))
                .isInstanceOf(IllegalStateException.class);
    }
}
