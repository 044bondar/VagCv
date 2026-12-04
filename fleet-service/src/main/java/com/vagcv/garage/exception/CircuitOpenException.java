package com.vagcv.garage.exception;

/**
 * Автоматичний вимикач розімкнений: виклик ВІДХИЛЕНО, не дійшовши до сервісу B.
 * Свідомо НЕ нащадок RemoteUnavailableException: це інший стан ("ми навіть не пробували"), а не "спробували, але не вийшло",
 * тому retry його не повторює, а ApiExceptionHandler дає окреме пояснення у відповіді 503.
 */
public class CircuitOpenException extends RuntimeException {
    public CircuitOpenException(String message, Throwable cause) {
        super(message, cause);
    }
}
