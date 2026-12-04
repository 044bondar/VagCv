package com.vagcv.garage.batch;

import com.vagcv.garage.domain.Vehicle;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.batch.core.SkipListener;
import org.springframework.batch.item.file.FlatFileParseException;
import org.springframework.stereotype.Component;

/** Кожен пропущений рядок -> один WARN-рядок у логу: номер рядка у файлі + причина (вимога п.8). */
@Component
public class ImportSkipListener implements SkipListener<VehicleCsvRow, Vehicle> {

    private static final Logger log = LoggerFactory.getLogger("com.vagcv.garage.batch.IMPORT");

    @Override
    public void onSkipInRead(Throwable t) {
        if (t instanceof FlatFileParseException e) {
            // Reader обгортає нашу помилку в "Parsing error at line..., resource=[повний шлях]"; причина - у cause.
            String reason = e.getCause() != null ? e.getCause().getMessage() : e.getMessage();
            log.warn("IMPORT SKIP row={} stage=read reason=\"{}\" input=\"{}\"", e.getLineNumber(), reason, e.getInput());
        } else {
            log.warn("IMPORT SKIP row=? stage=read reason=\"{}\"", t.getMessage());
        }
    }

    @Override
    public void onSkipInProcess(VehicleCsvRow item, Throwable t) {
        log.warn("IMPORT SKIP row={} stage=process vin={} reason=\"{}\"", item.lineNumber(), item.vin(), t.getMessage());
    }

    @Override
    public void onSkipInWrite(Vehicle item, Throwable t) {
        log.warn("IMPORT SKIP stage=write vin={} reason=\"{}\"", item.getVin(), t.getMessage());
    }
}
