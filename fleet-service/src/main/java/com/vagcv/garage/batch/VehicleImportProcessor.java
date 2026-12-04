package com.vagcv.garage.batch;

import com.vagcv.garage.domain.Vehicle;
import com.vagcv.garage.domain.VehicleStatus;
import com.vagcv.garage.dto.VehicleRequestDto;
import com.vagcv.garage.repository.VehicleRepository;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import org.springframework.batch.item.ItemProcessor;

/**
 * Серце імпорту. Для кожного рядка:
 *  1) валідує ТИМИ САМИМИ правилами, що й REST (Bean Validation на VehicleRequestDto) - інакше InvalidVehicleRowException (skip);
 *  2) відхиляє дубль VIN у межах одного файлу;
 *  3) шукає авто за VIN: немає -> створює нове (IN_REPAIR); є і дані ті самі -> повертає null (FILTER, не пишемо);
 *     є і дані інші -> оновлює; проданого (SOLD) авто імпорт не чіпає -> skip.
 *
 * Створюється на кожен запуск (@StepScope), тому "пам'ять про VIN у файлі" не живе між запусками.
 * Мапа vin->рядок, а не Set: після skip крок "перечитує" chunk по одному елементу і ПОВТОРНО обробляє
 * вже бачені рядки; той самий рядок має проходити вдруге, а інший рядок з тим самим VIN - ні.
 */
public class VehicleImportProcessor implements ItemProcessor<VehicleCsvRow, Vehicle> {

    private final VehicleRepository vehicles;
    private final Validator validator;
    private final Map<String, Integer> seenVins = new HashMap<>();

    public VehicleImportProcessor(VehicleRepository vehicles, Validator validator) {
        this.vehicles = vehicles;
        this.validator = validator;
    }

    @Override
    public Vehicle process(VehicleCsvRow row) {
        validate(row);
        Integer firstSeenAt = seenVins.putIfAbsent(row.vin(), row.lineNumber());
        if (firstSeenAt != null && firstSeenAt != row.lineNumber()) {
            throw new InvalidVehicleRowException(row.lineNumber(),
                    "duplicate VIN " + row.vin() + " in file (first seen at row " + firstSeenAt + ")");
        }

        Optional<Vehicle> existing = vehicles.findByVin(row.vin());
        if (existing.isEmpty()) {
            Vehicle created = new Vehicle();
            created.setVin(row.vin());
            copyData(row, created);
            created.setStatus(VehicleStatus.IN_REPAIR);
            return created;
        }

        Vehicle vehicle = existing.get();
        if (vehicle.getStatus() == VehicleStatus.SOLD) {
            throw new InvalidVehicleRowException(row.lineNumber(),
                    "vehicle " + row.vin() + " is already SOLD and cannot be changed by import");
        }
        if (isUnchanged(vehicle, row)) {
            return null;                                   // null = відфільтровано: filterCount++, у writer не потрапляє
        }
        copyData(row, vehicle);
        return vehicle;
    }

    private void validate(VehicleCsvRow row) {
        VehicleRequestDto dto = new VehicleRequestDto(row.vin(), row.brand(), row.model(), row.manufactureYear(),
                row.mileageKm(), row.purchasePrice(), row.targetResalePrice());
        var violations = validator.validate(dto);
        if (!violations.isEmpty()) {
            String reason = violations.stream()
                    .map(ConstraintViolation::getMessage)
                    .sorted()
                    .collect(Collectors.joining("; "));
            throw new InvalidVehicleRowException(row.lineNumber(), reason);
        }
    }

    private static void copyData(VehicleCsvRow row, Vehicle v) {
        v.setBrand(row.brand());
        v.setModel(row.model());
        v.setManufactureYear(row.manufactureYear());
        v.setMileageKm(row.mileageKm());
        v.setPurchasePrice(row.purchasePrice());
        v.setTargetResalePrice(row.targetResalePrice());
    }

    static boolean isUnchanged(Vehicle v, VehicleCsvRow row) {
        return row.brand().equals(v.getBrand())
                && row.model().equals(v.getModel())
                && row.manufactureYear() == v.getManufactureYear()
                && row.mileageKm() == v.getMileageKm()
                && v.getPurchasePrice() != null && row.purchasePrice().compareTo(v.getPurchasePrice()) == 0
                && v.getTargetResalePrice() != null && row.targetResalePrice().compareTo(v.getTargetResalePrice()) == 0;
    }
}
