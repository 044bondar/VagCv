package com.vagcv.garage.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.vagcv.common.dto.MarketPriceDto;
import com.vagcv.common.dto.VinHistoryDto;
import com.vagcv.garage.domain.VehicleStatus;
import com.vagcv.garage.dto.VehicleResponseDto;
import com.vagcv.garage.exception.RemoteNotFoundException;
import com.vagcv.garage.exception.RemoteUnavailableException;
import com.vagcv.garage.integration.MarketPriceLookup;
import com.vagcv.garage.integration.VinHistoryLookup;
import java.math.BigDecimal;
import java.time.Instant;
import org.junit.jupiter.api.Test;

/** Сервіс залежить лише від портів: у тесті вони - прості моки, без HTTP і gRPC. */
class VehicleInsightServiceTest {

    private final VehicleService vehicleService = mock(VehicleService.class);
    private final MarketPriceLookup prices = mock(MarketPriceLookup.class);
    private final VinHistoryLookup histories = mock(VinHistoryLookup.class);
    private final VehicleInsightService service = new VehicleInsightService(vehicleService, prices, histories);

    private VehicleResponseDto golf() {
        return new VehicleResponseDto(1L, "WVWZZZ1KZAW123456", "Volkswagen", "Golf", 2012, 185000,
                new BigDecimal("5200.00"), new BigDecimal("6900.00"), new BigDecimal("1700.00"),
                VehicleStatus.IN_REPAIR, Instant.parse("2026-01-01T00:00:00Z"), "system",
                Instant.parse("2026-01-01T00:00:00Z"), "system");
    }

    @Test
    void comparesTargetPriceWithMarket() {
        when(vehicleService.findById(1L)).thenReturn(golf());
        when(prices.findPrice("Volkswagen", "Golf", 2012))
                .thenReturn(new MarketPriceDto("Volkswagen", "Golf", 2012, new BigDecimal("5456.00")));

        var result = service.compareWithMarket(1L);

        assertThat(result.marketPrice()).isEqualByComparingTo("5456.00");
        assertThat(result.difference()).isEqualByComparingTo("1444.00");
    }

    @Test
    void vinHistoryUsesVinOfTheVehicle() {
        when(vehicleService.findById(1L)).thenReturn(golf());
        when(histories.findHistory("WVWZZZ1KZAW123456"))
                .thenReturn(new VinHistoryDto("WVWZZZ1KZAW123456", 1, 3, false));

        assertThat(service.vinHistory(1L).owners()).isEqualTo(3);
    }

    @Test
    void remoteNotFoundPropagatesAsOwnException() {
        when(vehicleService.findById(1L)).thenReturn(golf());
        when(prices.findPrice("Volkswagen", "Golf", 2012)).thenThrow(new RemoteNotFoundException("no price"));

        assertThatThrownBy(() -> service.compareWithMarket(1L)).isInstanceOf(RemoteNotFoundException.class);
    }

    @Test
    void remoteUnavailablePropagatesAsOwnException() {
        when(vehicleService.findById(1L)).thenReturn(golf());
        when(histories.findHistory("WVWZZZ1KZAW123456")).thenThrow(new RemoteUnavailableException("down"));

        assertThatThrownBy(() -> service.vinHistory(1L)).isInstanceOf(RemoteUnavailableException.class);
    }
}
