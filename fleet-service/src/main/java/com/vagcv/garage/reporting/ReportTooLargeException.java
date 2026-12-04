package com.vagcv.garage.reporting;

/** Записів більше за garage.reporting.max-report-rows: відмовляємо ДО генерації й підказуємо, що робити. */
public class ReportTooLargeException extends RuntimeException {

    private final long rows;
    private final int limit;

    public ReportTooLargeException(long rows, int limit) {
        super("Report has " + rows + " rows but the limit is " + limit
                + ". Narrow it with the 'status' parameter or use the CSV export, which has no row limit.");
        this.rows = rows;
        this.limit = limit;
    }

    public long rows() {
        return rows;
    }

    public int limit() {
        return limit;
    }
}
