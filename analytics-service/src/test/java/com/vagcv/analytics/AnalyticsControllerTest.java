package com.vagcv.analytics;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(AnalyticsController.class)
@Import(MarginCalculator.class)
class AnalyticsControllerTest {

    @Autowired
    private MockMvc mvc;

    @Test
    void marginEndpointReturnsProfit() throws Exception {
        mvc.perform(post("/api/analytics/margin").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"purchasePrice\":5200,\"repairCost\":600,\"targetResalePrice\":6900}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.profit").value(1100));
    }

    @Test
    void invalidInputGives400() throws Exception {
        mvc.perform(post("/api/analytics/margin").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"repairCost\":600,\"targetResalePrice\":6900}"))
                .andExpect(status().isBadRequest());
    }
}
