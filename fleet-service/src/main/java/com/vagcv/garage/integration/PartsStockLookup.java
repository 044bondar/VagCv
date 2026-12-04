package com.vagcv.garage.integration;

import com.vagcv.common.dto.PartStockDto;

/** ПОРТ №3: залишок запчастини на складі. */
public interface PartsStockLookup {
    PartStockDto findStock(String partNumber);
}
