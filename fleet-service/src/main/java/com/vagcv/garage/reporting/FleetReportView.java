package com.vagcv.garage.reporting;

import java.util.List;
import lombok.Builder;
import lombok.Value;

/** Дані адміністративного звіту. */
@Value
@Builder
public class FleetReportView {
    String company;
    String generatedAt;
    String preparedBy;
    String filter;
    int rowCount;
    List<Row> rows;
    String totalPurchase;
    String totalTarget;
    String totalProfit;

    @Value
    @Builder
    public static class Row {
        int position;
        String id;
        String vin;
        String brand;
        String model;
        String year;
        String mileage;
        String purchasePrice;
        String targetPrice;
        String profit;
        String status;
    }
}
