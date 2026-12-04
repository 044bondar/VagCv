package com.vagcv.garage.idempotency;

import org.springframework.http.HttpStatus;

/** Порушення правил ключа ідемпотентності: 400 (некоректний ключ), 409 (запит ще виконується), 422 (інше тіло запиту). */
public class IdempotencyException extends RuntimeException {

    private final HttpStatus status;

    public IdempotencyException(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }

    public HttpStatus status() {
        return status;
    }
}
