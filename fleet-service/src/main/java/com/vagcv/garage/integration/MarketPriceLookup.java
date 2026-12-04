package com.vagcv.garage.integration;

import com.vagcv.common.dto.MarketPriceDto;

/** ПОРТ №1: ринкова ціна авто. Реалізація (HTTP чи gRPC) вибирається конфігурацією. */
public interface MarketPriceLookup {
    /** @throws com.vagcv.garage.exception.RemoteNotFoundException якщо моделі немає в каталозі
     *  @throws com.vagcv.garage.exception.RemoteUnavailableException якщо сервіс недоступний */
    MarketPriceDto findPrice(String brand, String model, int year);
}
