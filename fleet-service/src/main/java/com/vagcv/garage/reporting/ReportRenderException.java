package com.vagcv.garage.reporting;

/** Помилка шаблону або рендерингу PDF. Клієнт отримує помилку (500), а не напівпорожній файл. */
public class ReportRenderException extends RuntimeException {
    public ReportRenderException(String message, Throwable cause) {
        super(message, cause);
    }

    public ReportRenderException(String message) {
        super(message);
    }
}
