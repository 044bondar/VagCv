package com.vagcv.analytics;

import com.vagcv.common.dto.MarginRequest;
import com.vagcv.common.dto.MarginResponse;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/analytics")
public class AnalyticsController {

    private final MarginCalculator calculator;

    public AnalyticsController(MarginCalculator calculator) {
        this.calculator = calculator;
    }

    @PostMapping("/margin")
    public MarginResponse margin(@RequestBody MarginRequest request) {
        return calculator.calculate(request);
    }

    @ExceptionHandler(IllegalArgumentException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public Map<String, String> badRequest(IllegalArgumentException e) {
        return Map.of("error", e.getMessage());
    }
}
