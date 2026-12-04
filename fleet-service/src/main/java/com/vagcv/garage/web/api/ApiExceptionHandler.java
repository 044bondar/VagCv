package com.vagcv.garage.web.api;

import com.vagcv.garage.exception.ConflictException;
import com.vagcv.garage.exception.NotFoundException;
import com.vagcv.garage.exception.RemoteNotFoundException;
import com.vagcv.garage.exception.RemoteUnavailableException;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** Єдиний формат помилок REST API (RFC 7807 ProblemDetail). AccessDenied тут свідомо НЕ обробляється - це робить Spring Security (403). */
@RestControllerAdvice(basePackages = "com.vagcv.garage.web.api")
public class ApiExceptionHandler {

    @ExceptionHandler(NotFoundException.class)
    ProblemDetail notFound(NotFoundException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
    }

    /** Віддалений сервіс каже "не знайдено" (HTTP 404 або gRPC NOT_FOUND) -> 404. */
    @ExceptionHandler(RemoteNotFoundException.class)
    ProblemDetail remoteNotFound(RemoteNotFoundException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
    }

    /** Віддалений сервіс недоступний (з'єднання, тайм-аут/deadline, 5xx, інший статус) -> 503. */
    @ExceptionHandler(RemoteUnavailableException.class)
    ProblemDetail remoteUnavailable(RemoteUnavailableException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE, ex.getMessage());
    }

    @ExceptionHandler(ConflictException.class)
    ProblemDetail conflict(ConflictException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, ex.getMessage());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ProblemDetail validation(MethodArgumentNotValidException ex) {
        Map<String, String> errors = new LinkedHashMap<>();
        ex.getBindingResult().getFieldErrors()
                .forEach(e -> errors.merge(e.getField(), String.valueOf(e.getDefaultMessage()), (a, b) -> a + "; " + b));
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Validation failed");
        problem.setProperty("errors", errors);
        return problem;
    }
}
