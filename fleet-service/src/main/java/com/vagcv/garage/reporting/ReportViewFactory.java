package com.vagcv.garage.reporting;

import com.vagcv.garage.domain.Vehicle;
import com.vagcv.garage.domain.VehicleStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Component;

/** Entity -> дані для друку. Єдине місце, де розв'язуються дати, зона, суми й підписи. */
@Component
public class ReportViewFactory {

    private final ReportingProperties props;
    private final ReportFormats fmt;
    private final InvoiceCalculator calculator;

    public ReportViewFactory(ReportingProperties props, ReportFormats fmt, InvoiceCalculator calculator) {
        this.props = props;
        this.fmt = fmt;
        this.calculator = calculator;
    }

    public VehicleCardView card(Vehicle v, Instant now, String preparedBy) {
        BigDecimal profit = v.getTargetResalePrice().subtract(v.getPurchasePrice());
        return VehicleCardView.builder()
                .company(props.companyName())
                .issuedAt(fmt.dateTime(now))
                .preparedBy(preparedBy)
                .id(String.valueOf(v.getId()))
                .vin(v.getVin())
                .brand(v.getBrand())
                .model(v.getModel())
                .year(String.valueOf(v.getManufactureYear()))
                .mileage(fmt.integer(v.getMileageKm()) + " км")
                .status(fmt.status(v.getStatus()))
                .purchasePrice(fmt.money(v.getPurchasePrice()))
                .targetPrice(fmt.money(v.getTargetResalePrice()))
                .expectedProfit(fmt.money(profit))
                .createdAt(fmt.dateTime(v.getCreatedAt()))
                .createdBy(v.getCreatedBy())
                .updatedAt(fmt.dateTime(v.getUpdatedAt()))
                .updatedBy(v.getUpdatedBy())
                .build();
    }

    public InvoiceView invoice(Vehicle v, String number, Instant issuedAt, String preparedBy) {
        InvoiceAmounts a = calculator.calculate(v.getTargetResalePrice(), v.getMileageKm());
        List<InvoiceView.Line> lines = List.of(
                InvoiceView.Line.builder().position(1)
                        .description("Автомобіль " + v.getBrand() + " " + v.getModel() + ", " + v.getManufactureYear() + " р.в.")
                        .quantity("1").unitPrice(fmt.number(a.carPrice())).amount(fmt.number(a.carPrice())).build(),
                InvoiceView.Line.builder().position(2)
                        .description("Передпродажна підготовка")
                        .quantity("1").unitPrice(fmt.number(a.prepFee())).amount(fmt.number(a.prepFee())).build());
        return InvoiceView.builder()
                .company(props.companyName())
                .number(number)
                .issuedAt(fmt.dateTime(issuedAt))
                .preparedBy(preparedBy)
                .vin(v.getVin())
                .brand(v.getBrand())
                .model(v.getModel())
                .year(String.valueOf(v.getManufactureYear()))
                .mileage(fmt.integer(v.getMileageKm()) + " км")
                .lines(lines)
                .subtotal(fmt.money(a.subtotal()))
                .discountLabel(a.hasDiscount() ? "Знижка за пробіг " + fmt.percent(a.discountPercent()) : null)
                .discountAmount(a.hasDiscount() ? "-" + fmt.money(a.discount()) : null)
                .net(fmt.money(a.net()))
                .vatLabel("ПДВ " + fmt.percent(a.vatPercent()))
                .vatAmount(fmt.money(a.vat()))
                .total(fmt.money(a.total()))
                .build();
    }

    public FleetReportView fleetReport(List<Vehicle> vehicles, VehicleStatus filter, Instant now, String preparedBy) {
        List<FleetReportView.Row> rows = new ArrayList<>(vehicles.size());
        BigDecimal purchase = BigDecimal.ZERO;
        BigDecimal target = BigDecimal.ZERO;
        int position = 1;
        for (Vehicle v : vehicles) {
            purchase = purchase.add(v.getPurchasePrice());
            target = target.add(v.getTargetResalePrice());
            rows.add(FleetReportView.Row.builder()
                    .position(position++)
                    .id(String.valueOf(v.getId()))
                    .vin(v.getVin())
                    .brand(v.getBrand())
                    .model(v.getModel())
                    .year(String.valueOf(v.getManufactureYear()))
                    .mileage(fmt.integer(v.getMileageKm()))
                    .purchasePrice(fmt.number(v.getPurchasePrice()))
                    .targetPrice(fmt.number(v.getTargetResalePrice()))
                    .profit(fmt.number(v.getTargetResalePrice().subtract(v.getPurchasePrice())))
                    .status(fmt.status(v.getStatus()))
                    .build());
        }
        return FleetReportView.builder()
                .company(props.companyName())
                .generatedAt(fmt.dateTime(now))
                .preparedBy(preparedBy)
                .filter(filter == null ? "усі автомобілі" : "статус: " + fmt.status(filter))
                .rowCount(rows.size())
                .rows(rows)
                .totalPurchase(fmt.money(purchase))
                .totalTarget(fmt.money(target))
                .totalProfit(fmt.money(target.subtract(purchase)))
                .build();
    }
}
