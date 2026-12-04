package com.vagcv.garage.reporting;

import lombok.Builder;
import lombok.Value;

/** Дані для друку картки авто (НЕ entity). Усе вже відформатоване в Java. */
@Value
@Builder
public class VehicleCardView {
    String company;
    String issuedAt;
    String preparedBy;
    String id;
    String vin;
    String brand;
    String model;
    String year;
    String mileage;
    String status;
    String purchasePrice;
    String targetPrice;
    String expectedProfit;
    String createdAt;
    String createdBy;
    String updatedAt;
    String updatedBy;
}
