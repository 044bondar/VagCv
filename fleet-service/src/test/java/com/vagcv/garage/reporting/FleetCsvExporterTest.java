package com.vagcv.garage.reporting;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class FleetCsvExporterTest {

    @Test
    void plainValueIsUnchanged() {
        assertThat(FleetCsvExporter.csvCell("Audi", ";")).isEqualTo("Audi");
    }

    @Test
    void delimiterQuotesAndNewlinesAreQuoted() {
        assertThat(FleetCsvExporter.csvCell("a;b", ";")).isEqualTo("\"a;b\"");
        assertThat(FleetCsvExporter.csvCell("say \"hi\"", ";")).isEqualTo("\"say \"\"hi\"\"\"");
        assertThat(FleetCsvExporter.csvCell("a\nb", ";")).isEqualTo("\"a\nb\"");
    }

    @Test
    void formulaPrefixIsNeutralised() {
        assertThat(FleetCsvExporter.csvCell("=SUM(A1)", ";")).isEqualTo("'=SUM(A1)");
        assertThat(FleetCsvExporter.csvCell("@cmd", ";")).startsWith("'");
    }

    @Test
    void nullIsEmpty() {
        assertThat(FleetCsvExporter.csvCell(null, ";")).isEmpty();
    }
}
