package com.vagcv.garage.integration;

import java.util.Locale;

/** Допустимі значення integration.analytics.client. Невідоме значення -> помилка при старті. */
public enum AdapterType {
    HTTP, GRPC;

    public static AdapterType parse(String value) {
        if (value != null) {
            switch (value.trim().toLowerCase(Locale.ROOT)) {
                case "http":
                    return HTTP;
                case "grpc":
                    return GRPC;
                default:
                    break;
            }
        }
        throw new IllegalStateException("Unknown value '" + value + "' of property integration.analytics.client; "
                + "allowed values: http, grpc");
    }
}
