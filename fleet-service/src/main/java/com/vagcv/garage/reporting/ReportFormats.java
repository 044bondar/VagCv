package com.vagcv.garage.reporting;

import com.vagcv.garage.domain.VehicleStatus;
import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import org.springframework.stereotype.Component;

/** Уся підготовка рядків для друку (дати, зона, гроші, статуси) - тут, у Java. Шаблон лише підставляє готовий текст. */
@Component
public class ReportFormats {

    private final DateTimeFormatter dateTime;
    private final DateTimeFormatter date;
    private final String currency;

    public ReportFormats(ReportingProperties props) {
        ZoneId zone = ZoneId.of(props.zone());
        this.dateTime = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm").withZone(zone);
        this.date = DateTimeFormatter.ofPattern("dd.MM.yyyy").withZone(zone);
        this.currency = props.currency();
    }

    public String dateTime(Instant instant) {
        return instant == null ? "-" : dateTime.format(instant);
    }

    public String date(Instant instant) {
        return instant == null ? "-" : date.format(instant);
    }

    /** 1234567.5 -> "1 234 567,50" (нерозривні пробіли). */
    public String number(BigDecimal value) {
        if (value == null) {
            return "-";
        }
        DecimalFormatSymbols symbols = new DecimalFormatSymbols(Locale.ROOT);
        symbols.setGroupingSeparator(' ');
        symbols.setDecimalSeparator(',');
        return new DecimalFormat("#,##0.00", symbols).format(value);
    }

    public String money(BigDecimal value) {
        return value == null ? "-" : number(value) + " " + currency;
    }

    public String integer(int value) {
        DecimalFormatSymbols symbols = new DecimalFormatSymbols(Locale.ROOT);
        symbols.setGroupingSeparator(' ');
        return new DecimalFormat("#,##0", symbols).format(value);
    }

    public String percent(BigDecimal value) {
        return value.stripTrailingZeros().toPlainString() + "%";
    }

    public String status(VehicleStatus status) {
        if (status == null) {
            return "-";
        }
        return switch (status) {
            case IN_REPAIR -> "В ремонті";
            case READY_FOR_SALE -> "Готове до продажу";
            case SOLD -> "Продано";
        };
    }

    public String currency() {
        return currency;
    }
}
