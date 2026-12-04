package com.vagcv.garage.web.api;

import static org.assertj.core.api.Assertions.assertThat;

import com.vagcv.garage.exception.CircuitOpenException;
import com.vagcv.garage.exception.RemoteNotFoundException;
import com.vagcv.garage.exception.RemoteUnavailableException;
import com.vagcv.garage.idempotency.IdempotencyException;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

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

    @Test
    void circuitOpenIs503WithExplanation() {
        var problem = handler.circuitOpen(new CircuitOpenException(
                "analytics-service is temporarily unavailable: circuit breaker 'analytics' is OPEN", null));
        assertThat(problem.getStatus()).isEqualTo(503);
        assertThat(problem.getDetail()).contains("circuit breaker").contains("OPEN");
    }

    @Test
    void circuitOpenIsNotARemoteUnavailableException() {
        // різні типи: розімкнений вимикач ("не пробували") відрізняється від збою виклику ("пробували, не вийшло")
        assertThat(RemoteUnavailableException.class.isAssignableFrom(CircuitOpenException.class)).isFalse();
    }

    @Test
    void idempotencyViolationsKeepTheirStatus() {
        assertThat(handler.idempotency(new IdempotencyException(HttpStatus.UNPROCESSABLE_ENTITY, "x")).getStatus()).isEqualTo(422);
        assertThat(handler.idempotency(new IdempotencyException(HttpStatus.CONFLICT, "x")).getStatus()).isEqualTo(409);
        assertThat(handler.idempotency(new IdempotencyException(HttpStatus.BAD_REQUEST, "x")).getStatus()).isEqualTo(400);
    }
}
