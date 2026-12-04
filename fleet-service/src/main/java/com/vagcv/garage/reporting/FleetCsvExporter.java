package com.vagcv.garage.reporting;

import com.vagcv.garage.domain.VehicleStatus;
import java.io.IOException;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * CSV-експорт автопарку потоком (ЛР 12, user story): рядки читаються курсором (fetchSize) і одразу
 * пишуться у відповідь, тож пам'ять не залежить від розміру таблиці, а сервіс не «зависає» на великих даних.
 */
@Service
public class FleetCsvExporter {

    private static final String[] HEADER = {"id", "vin", "brand", "model", "year", "mileage_km",
            "purchase_price", "target_resale_price", "status"};

    private final JdbcTemplate jdbc;
    private final ReportingProperties props;

    public FleetCsvExporter(JdbcTemplate jdbc, ReportingProperties props) {
        this.jdbc = jdbc;
        this.props = props;
    }

    @Transactional(readOnly = true)
    public void write(OutputStream out, VehicleStatus status) throws IOException {
        Writer w = new OutputStreamWriter(out, StandardCharsets.UTF_8);
        w.write('﻿');                                   // BOM: Excel правильно розпізнає UTF-8
        String sql = "SELECT id, vin, brand, model, manufacture_year, mileage_km, purchase_price, target_resale_price, status "
                + "FROM vehicles" + (status == null ? "" : " WHERE status = ?") + " ORDER BY id";
        writeLine(w, HEADER);
        try {
            // fetchSize працює як курсор лише в транзакції (тому @Transactional(readOnly = true))
            jdbc.query(con -> {
                var ps = con.prepareStatement(sql);
                ps.setFetchSize(500);
                if (status != null) {
                    ps.setString(1, status.name());
                }
                return ps;
            }, rs -> {
                try {
                    writeLine(w, new String[]{rs.getString(1), rs.getString(2), rs.getString(3), rs.getString(4),
                            rs.getString(5), rs.getString(6), rs.getString(7), rs.getString(8), rs.getString(9)});
                } catch (IOException e) {
                    throw new java.io.UncheckedIOException(e);
                }
            });
        } catch (java.io.UncheckedIOException e) {
            throw e.getCause();
        }
        w.flush();
    }

    private void writeLine(Writer w, String[] cells) throws IOException {
        for (int i = 0; i < cells.length; i++) {
            if (i > 0) {
                w.write(props.csvDelimiter());
            }
            w.write(csvCell(cells[i], props.csvDelimiter()));
        }
        w.write("\r\n");
    }

    /** Екранування: лапки/роздільник/переноси + захист від формул Excel (=, +, -, @ на початку). */
    static String csvCell(String value, String delimiter) {
        if (value == null) {
            return "";
        }
        String v = value;
        if (!v.isEmpty() && "=+-@\t\r".indexOf(v.charAt(0)) >= 0) {
            v = "'" + v;
        }
        if (v.contains(delimiter) || v.contains("\"") || v.contains("\n") || v.contains("\r")) {
            return "\"" + v.replace("\"", "\"\"") + "\"";
        }
        return v;
    }
}
