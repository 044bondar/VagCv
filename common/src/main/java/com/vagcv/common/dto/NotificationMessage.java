package com.vagcv.common.dto;

/** Повідомлення, яке сервіс сповіщень приймає від інших сервісів. */
public record NotificationMessage(String recipient, String subject, String body) {
}
