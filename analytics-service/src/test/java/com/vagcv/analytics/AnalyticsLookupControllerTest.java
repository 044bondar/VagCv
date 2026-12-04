package com.vagcv.analytics;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(AnalyticsLookupController.class)
@Import({MarketCatalog.class, VinRegistry.class, PartsInventory.class})
class AnalyticsLookupControllerTest {

    @Autowired
    private MockMvc mvc;

    @Test
    void marketPriceFound() throws Exception {
        mvc.perform(get("/api/analytics/market-price").param("brand", "Audi").param("model", "A4").param("year", "2015"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.price").value(8200.0));
    }

    @Test
    void unknownVinIs404() throws Exception {
        mvc.perform(get("/api/analytics/vin/UNKNOWN00000000000")).andExpect(status().isNotFound());
    }

    @Test
    void knownVinIs200() throws Exception {
        mvc.perform(get("/api/analytics/vin/TMBJJ7NE0H0112233"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mileageRollbackSuspected").value(true));
    }

    @Test
    void unknownPartIs404AndKnownPartIs200() throws Exception {
        mvc.perform(get("/api/analytics/parts/NOPE")).andExpect(status().isNotFound());
        mvc.perform(get("/api/analytics/parts/BRK-001"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.quantity").value(12));
    }

    @Test
    void invalidYearIs400() throws Exception {
        mvc.perform(get("/api/analytics/market-price").param("brand", "Audi").param("model", "A4").param("year", "1800"))
                .andExpect(status().isBadRequest());
    }
}
