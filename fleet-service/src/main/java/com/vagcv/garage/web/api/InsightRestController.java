package com.vagcv.garage.web.api;

import com.vagcv.common.dto.PartStockDto;
import com.vagcv.common.dto.VinHistoryDto;
import com.vagcv.garage.dto.MarketComparisonDto;
import com.vagcv.garage.integration.PartsStockLookup;
import com.vagcv.garage.service.VehicleInsightService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Три бізнес-дії, що ходять в analytics-service через порти (не знаючи, HTTP це чи gRPC). */
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class InsightRestController {

    private final VehicleInsightService insights;
    private final PartsStockLookup partsStock;

    @GetMapping("/vehicles/{id}/market-price")
    public MarketComparisonDto marketPrice(@PathVariable Long id) {
        return insights.compareWithMarket(id);
    }

    @GetMapping("/vehicles/{id}/vin-history")
    public VinHistoryDto vinHistory(@PathVariable Long id) {
        return insights.vinHistory(id);
    }

    @GetMapping("/parts/{partNumber}/stock")
    public PartStockDto partStock(@PathVariable String partNumber) {
        return partsStock.findStock(partNumber);
    }
}
