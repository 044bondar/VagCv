package com.vagcv.common.dto;

/** Історія авто за VIN. */
public record VinHistoryDto(String vin, int accidents, int owners, boolean mileageRollbackSuspected) {
}
