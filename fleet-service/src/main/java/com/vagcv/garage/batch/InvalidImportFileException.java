package com.vagcv.garage.batch;

/** Назва файлу не пройшла перевірку (не з нашої теки / недозволені символи / не .csv) -> HTTP 400. */
public class InvalidImportFileException extends RuntimeException {
    public InvalidImportFileException(String message) {
        super(message);
    }
}
