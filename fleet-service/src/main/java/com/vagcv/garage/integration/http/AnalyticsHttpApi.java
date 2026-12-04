package com.vagcv.garage.integration.http;

import com.vagcv.common.dto.MarketPriceDto;
import com.vagcv.common.dto.PartStockDto;
import com.vagcv.common.dto.VinHistoryDto;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;

/** ДЕКЛАРАТИВНИЙ HTTP-клієнт (Spring HTTP Interface): методи описані анотаціями, реалізацію генерує Spring. */
@HttpExchange("/api/analytics")
public interface AnalyticsHttpApi {

    @GetExchange("/market-price")
    MarketPriceDto marketPrice(@RequestParam("brand") String brand,
                               @RequestParam("model") String model,
                               @RequestParam("year") int year);

    @GetExchange("/vin/{vin}")
    VinHistoryDto vinHistory(@PathVariable("vin") String vin);

    @GetExchange("/parts/{partNumber}")
    PartStockDto partStock(@PathVariable("partNumber") String partNumber);
}
