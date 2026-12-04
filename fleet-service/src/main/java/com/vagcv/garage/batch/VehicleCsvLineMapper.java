package com.vagcv.garage.batch;

import java.util.Locale;
import org.springframework.batch.item.file.FlatFileParseException;
import org.springframework.batch.item.file.LineMapper;
import org.springframework.batch.item.file.transform.DelimitedLineTokenizer;
import org.springframework.batch.item.file.transform.FieldSet;

/**
 * Рядок CSV -> VehicleCsvRow. Власний LineMapper, бо тільки він отримує НОМЕР рядка (lineNumber),
 * який потрібен для логу пропусків. Формат: vin,brand,model,manufactureYear,mileageKm,purchasePrice,targetResalePrice.
 * Будь-яка помилка розбору (не те число колонок, не число в числовому полі) -> FlatFileParseException (skippable).
 */
public class VehicleCsvLineMapper implements LineMapper<VehicleCsvRow> {

    public static final String[] COLUMNS = {
            "vin", "brand", "model", "manufactureYear", "mileageKm", "purchasePrice", "targetResalePrice"};

    private final DelimitedLineTokenizer tokenizer = new DelimitedLineTokenizer(DelimitedLineTokenizer.DELIMITER_COMMA);

    public VehicleCsvLineMapper() {
        tokenizer.setNames(COLUMNS);
        tokenizer.setStrict(true);          // кількість колонок має збігатися, інакше - помилка рядка
    }

    @Override
    public VehicleCsvRow mapLine(String line, int lineNumber) {
        try {
            FieldSet fs = tokenizer.tokenize(line);
            return new VehicleCsvRow(
                    lineNumber,
                    fs.readString("vin").trim().toUpperCase(Locale.ROOT),
                    fs.readString("brand").trim(),
                    fs.readString("model").trim(),
                    fs.readInt("manufactureYear"),
                    fs.readInt("mileageKm"),
                    fs.readBigDecimal("purchasePrice"),
                    fs.readBigDecimal("targetResalePrice"));
        } catch (RuntimeException e) {
            throw new FlatFileParseException("malformed row: " + e.getMessage(), e, line, lineNumber);
        }
    }
}
