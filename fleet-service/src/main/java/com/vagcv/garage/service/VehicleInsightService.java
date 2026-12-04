package com.vagcv.garage.service;

import com.vagcv.common.dto.MarketPriceDto;
import com.vagcv.common.dto.VinHistoryDto;
import com.vagcv.garage.dto.MarketComparisonDto;
import com.vagcv.garage.dto.VehicleResponseDto;
import com.vagcv.garage.integration.MarketPriceLookup;
import com.vagcv.garage.integration.VinHistoryLookup;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/** Бізнес-дії, яким потрібні дані analytics-service. Залежить ЛИШЕ від портів. */
@Service
@RequiredArgsConstructor
public class VehicleInsightService {

    private final VehicleService vehicleService;
    private final MarketPriceLookup marketPrices;
    private final VinHistoryLookup vinHistories;

    /** Бізнес-дія 1: чи реалістична цільова ціна відносно ринку. */
    public MarketComparisonDto compareWithMarket(Long vehicleId) {
        VehicleResponseDto vehicle = vehicleService.findById(vehicleId);
        MarketPriceDto market = marketPrices.findPrice(vehicle.brand(), vehicle.model(), vehicle.manufactureYear());
        return new MarketComparisonDto(vehicle.id(), vehicle.brand(), vehicle.model(),
                vehicle.targetResalePrice(), market.price(), vehicle.targetResalePrice().subtract(market.price()));
    }

    /** Бізнес-дія 2: історія авто за його VIN (ДТП, власники, підозра на скрутку пробігу). */
    public VinHistoryDto vinHistory(Long vehicleId) {
        VehicleResponseDto vehicle = vehicleService.findById(vehicleId);
        return vinHistories.findHistory(vehicle.vin());
    }
}
