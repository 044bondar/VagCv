package com.vagcv.garage.batch;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/** Стан запуску імпорту, прочитаний з таблиць BATCH_*: лічильники прочитано/записано/відфільтровано/пропущено. */
public record ImportStatusDto(
        long executionId,
        String status,
        String exitCode,
        String exitMessage,
        LocalDateTime startTime,
        LocalDateTime endTime,
        Map<String, String> parameters,
        List<StepDto> steps) {

    public record StepDto(
            String name,
            String status,
            long read,
            long written,
            long filtered,
            long skipped,
            long readSkipped,
            long processSkipped,
            long writeSkipped,
            long commits,
            long rollbacks) {
    }
}
