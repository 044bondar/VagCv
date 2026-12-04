package com.vagcv.garage.web.api;

import com.vagcv.garage.batch.InvalidImportFileException;
import com.vagcv.garage.exception.CircuitOpenException;
import com.vagcv.garage.exception.ConflictException;
import com.vagcv.garage.exception.NotFoundException;
import com.vagcv.garage.exception.RemoteNotFoundException;
import com.vagcv.garage.exception.RemoteUnavailableException;
import com.vagcv.garage.idempotency.IdempotencyException;
import com.vagcv.garage.reporting.ReportRenderException;
import com.vagcv.garage.reporting.ReportTooLargeException;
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

    /** ЛР 10: вимикач розімкнений, виклик відхилено без звернення до сервісу B -> 503 з поясненням причини. */
    @ExceptionHandler(CircuitOpenException.class)
    ProblemDetail circuitOpen(CircuitOpenException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE, ex.getMessage());
    }

    /** ЛР 10: порушення правил Idempotency-Key (400 / 409 / 422). */
    @ExceptionHandler(IdempotencyException.class)
    ProblemDetail idempotency(IdempotencyException ex) {
        return ProblemDetail.forStatusAndDetail(ex.status(), ex.getMessage());
    }

    @ExceptionHandler(ConflictException.class)
    ProblemDetail conflict(ConflictException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, ex.getMessage());
    }

    /** ЛР 11: некоректна/небезпечна назва файлу імпорту (path traversal тощо) -> 400. */
    @ExceptionHandler(InvalidImportFileException.class)
    ProblemDetail invalidImportFile(InvalidImportFileException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, ex.getMessage());
    }

    /** ЛР 12, п.5: забагато рядків для PDF - зрозуміла помилка, а не величезний файл. */
    @ExceptionHandler(ReportTooLargeException.class)
    ProblemDetail reportTooLarge(ReportTooLargeException ex) {
        ProblemDetail p = ProblemDetail.forStatusAndDetail(HttpStatus.UNPROCESSABLE_ENTITY,
                "Report has " + ex.rows() + " rows, the limit is " + ex.limit() + ". Narrow the filter (?status=) or use the CSV export.");
        p.setProperty("rows", ex.rows());
        p.setProperty("limit", ex.limit());
        return p;
    }

    /** ЛР 12, п.6: помилка шаблону/рендеру - клієнт отримує помилку, а не напівпорожній файл. Подробиці лише в лозі. */
    @ExceptionHandler(ReportRenderException.class)
    ProblemDetail reportRender(ReportRenderException ex) {
        org.slf4j.LoggerFactory.getLogger(ApiExceptionHandler.class).error("Report rendering failed", ex);
        return ProblemDetail.forStatusAndDetail(HttpStatus.INTERNAL_SERVER_ERROR, "Document could not be generated");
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
