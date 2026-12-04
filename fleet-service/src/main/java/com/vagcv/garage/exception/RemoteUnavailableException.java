package com.vagcv.garage.exception;

/**
 * Віддалений сервіс недоступний: відмова з'єднання, тайм-аут/deadline, 5xx або будь-який статус,
 * відмінний від "не знайдено". Решта програми бачить лише цей тип, а не FeignException/RestClientException/StatusRuntimeException.
 */
public class RemoteUnavailableException extends RuntimeException {
    public RemoteUnavailableException(String message) {
        super(message);
    }

    public RemoteUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
