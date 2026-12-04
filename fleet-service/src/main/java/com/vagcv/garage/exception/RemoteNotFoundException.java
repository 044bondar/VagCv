package com.vagcv.garage.exception;

/** Віддалений сервіс відповів, що запитаного елемента немає (HTTP 404 / gRPC NOT_FOUND). */
public class RemoteNotFoundException extends RuntimeException {
    public RemoteNotFoundException(String message) {
        super(message);
    }
}
