package com.vagcv.garage.web.api;

import static org.assertj.core.api.Assertions.assertThat;

import com.vagcv.garage.exception.RemoteNotFoundException;
import com.vagcv.garage.exception.RemoteUnavailableException;
import org.junit.jupiter.api.Test;

/** Власні винятки перетворюються на 404 і 503. */
class ApiExceptionHandlerRemoteTest {

    private final ApiExceptionHandler handler = new ApiExceptionHandler();

    @Test
    void remoteNotFoundIs404() {
        var problem = handler.remoteNotFound(new RemoteNotFoundException("analytics-service has no part X"));
        assertThat(problem.getStatus()).isEqualTo(404);
        assertThat(problem.getDetail()).contains("part X");
    }

    @Test
    void remoteUnavailableIs503() {
        var problem = handler.remoteUnavailable(new RemoteUnavailableException("analytics-service unavailable"));
        assertThat(problem.getStatus()).isEqualTo(503);
    }
}
