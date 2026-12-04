package com.vagcv.garage.integration;

/** Адаптер до analytics-service реалізує всі три порти. Є два адаптери: HTTP і gRPC. */
public interface AnalyticsPorts extends MarketPriceLookup, VinHistoryLookup, PartsStockLookup {
}
