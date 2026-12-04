package com.vagcv.garage.integration;

import com.vagcv.common.dto.VinHistoryDto;

/** ПОРТ №2: історія авто за VIN. */
public interface VinHistoryLookup {
    VinHistoryDto findHistory(String vin);
}
