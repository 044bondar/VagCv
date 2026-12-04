package com.vagcv.garage.reporting;

import java.util.List;
import lombok.Builder;
import lombok.Value;

/** Дані для друку рахунку (НЕ entity). discountLabel/discountAmount = null, якщо знижки немає. */
@Value
@Builder
public class InvoiceView {
    String company;
    String number;
    String issuedAt;
    String preparedBy;
    String vin;
    String brand;
    String model;
    String year;
    String mileage;
    List<Line> lines;
    String subtotal;
    String discountLabel;
    String discountAmount;
    String net;
    String vatLabel;
    String vatAmount;
    String total;

    @Value
    @Builder
    public static class Line {
        int position;
        String description;
        String quantity;
        String unitPrice;
        String amount;
    }
}
