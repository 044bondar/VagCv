package com.vagcv.garage.reporting;

/** Результат видачі документа: байти + метадані; replayed = true, якщо віддано раніше збережений. */
public record StoredDocument(String number, String fileName, String sha256, byte[] content, boolean replayed) {
}
