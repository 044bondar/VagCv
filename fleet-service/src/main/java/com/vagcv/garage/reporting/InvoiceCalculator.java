package com.vagcv.garage.reporting;

import java.math.BigDecimal;
import java.math.RoundingMode;
import org.springframework.stereotype.Component;

/**
 * Обчислення рахунку (вимога 3: знижки й підсумки - у Java, не в шаблоні).
 *
 *   subtotal = ціна авто + передпродажна підготовка
 *   знижка   = discountPercent % від ЦІНИ АВТО, якщо пробіг >= discountMileageKm (інакше 0)
 *   net      = subtotal - знижка
 *   ПДВ      = vatPercent % від net
 *   total    = net + ПДВ
 * Кожна проміжна сума округлюється до копійок (HALF_UP), тож рядки в документі завжди сходяться з підсумком.
 */
@Component
public class InvoiceCalculator {

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    private final ReportingProperties props;

    public InvoiceCalculator(ReportingProperties props) {
        this.props = props;
    }

    public InvoiceAmounts calculate(BigDecimal carPrice, int mileageKm) {
        BigDecimal prep = money(props.prepFee());
        BigDecimal subtotal = money(carPrice).add(prep);
        boolean discountApplies = mileageKm >= props.discountMileageKm() && props.discountPercent().signum() > 0;
        BigDecimal discountPercent = discountApplies ? props.discountPercent() : BigDecimal.ZERO;
        BigDecimal discount = percentOf(carPrice, discountPercent);
        BigDecimal net = subtotal.subtract(discount);
        BigDecimal vat = percentOf(net, props.vatPercent());
        return new InvoiceAmounts(money(carPrice), prep, subtotal, discountPercent, discount, net,
                props.vatPercent(), vat, net.add(vat));
    }

    private static BigDecimal percentOf(BigDecimal base, BigDecimal percent) {
        return base.multiply(percent).divide(HUNDRED, 2, RoundingMode.HALF_UP);
    }

    private static BigDecimal money(BigDecimal value) {
        return value.setScale(2, RoundingMode.HALF_UP);
    }
}
