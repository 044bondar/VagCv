package com.vagcv.analytics;

import com.vagcv.common.dto.MarketPriceDto;
import com.vagcv.common.dto.PartStockDto;
import com.vagcv.common.dto.VinHistoryDto;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** REST-спосіб отримати дані (другий спосіб - gRPC, див. AnalyticsGrpcService). */
@RestController
@RequestMapping("/api/analytics")
public class AnalyticsLookupController {

    private final MarketCatalog catalog;
    private final VinRegistry vinRegistry;
    private final PartsInventory inventory;

    public AnalyticsLookupController(MarketCatalog catalog, VinRegistry vinRegistry, PartsInventory inventory) {
        this.catalog = catalog;
        this.vinRegistry = vinRegistry;
        this.inventory = inventory;
    }

    @GetMapping("/market-price")
    public MarketPriceDto marketPrice(@RequestParam("brand") String brand,
                                      @RequestParam("model") String model,
                                      @RequestParam("year") int year) {
        return catalog.find(brand, model, year)
                .orElseThrow(() -> new NotFoundException("No market price for " + brand + " " + model));
    }

    @GetMapping("/vin/{vin}")
    public VinHistoryDto vin(@PathVariable("vin") String vin) {
        return vinRegistry.find(vin).orElseThrow(() -> new NotFoundException("VIN " + vin + " not found"));
    }

    @GetMapping("/parts/{partNumber}")
    public PartStockDto part(@PathVariable("partNumber") String partNumber) {
        return inventory.find(partNumber).orElseThrow(() -> new NotFoundException("Part " + partNumber + " not found"));
    }

    @ExceptionHandler(NotFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public Map<String, String> notFound(NotFoundException e) {
        return Map.of("error", e.getMessage());
    }

    @ExceptionHandler(IllegalArgumentException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public Map<String, String> badRequest(IllegalArgumentException e) {
        return Map.of("error", e.getMessage());
    }
}
