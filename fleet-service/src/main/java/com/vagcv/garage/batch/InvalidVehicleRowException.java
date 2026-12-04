package com.vagcv.garage.batch;

/** Рядок не пройшов бізнес-правила. Skippable: крок пропускає його (до skip-limit) і логує номер рядка та причину. */
public class InvalidVehicleRowException extends RuntimeException {

    private final int lineNumber;

    public InvalidVehicleRowException(int lineNumber, String reason) {
        super(reason);
        this.lineNumber = lineNumber;
    }

    public int lineNumber() {
        return lineNumber;
    }
}
