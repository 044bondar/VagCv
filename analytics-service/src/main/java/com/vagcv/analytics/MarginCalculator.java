package com.vagcv.analytics;

import com.vagcv.common.dto.MarginRequest;
import com.vagcv.common.dto.MarginResponse;
import java.math.BigDecimal;
import java.math.RoundingMode;
import org.springframework.stereotype.Service;

/** Рахує маржинальність угоди: собівартість = закупівля + ремонт; ROI = прибуток / собівартість * 100. */
@Service
public class MarginCalculator {

    public MarginResponse calculate(MarginRequest request) {
        BigDecimal purchase = require(request.purchasePrice(), "purchasePrice");
        BigDecimal repair = require(request.repairCost(), "repairCost");
        BigDecimal target = require(request.targetResalePrice(), "targetResalePrice");

        BigDecimal totalCost = purchase.add(repair);
        if (totalCost.signum() <= 0) {
            throw new IllegalArgumentException("total cost must be positive");
        }
        BigDecimal profit = target.subtract(totalCost);
        BigDecimal roi = profit.multiply(BigDecimal.valueOf(100)).divide(totalCost, 2, RoundingMode.HALF_UP);
        return new MarginResponse(totalCost, profit, roi);
    }

    private static BigDecimal require(BigDecimal value, String name) {
        if (value == null || value.signum() < 0) {
            throw new IllegalArgumentException(name + " is required and must be >= 0");
        }
        return value;
    }
}
