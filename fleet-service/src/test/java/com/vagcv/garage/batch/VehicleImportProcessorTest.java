package com.vagcv.garage.batch;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.vagcv.garage.domain.Vehicle;
import com.vagcv.garage.domain.VehicleStatus;
import com.vagcv.garage.repository.VehicleRepository;
import jakarta.validation.Validation;
import java.math.BigDecimal;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/** П.7: нове створює, існуюче оновлює, незмінене відфільтровує (null); погане - skippable виняток з номером рядка. */
class VehicleImportProcessorTest {

    private static final String VIN = "WVWZZZ1KZAW200001";

    private final VehicleRepository repository = mock(VehicleRepository.class);
    private final VehicleImportProcessor processor = new VehicleImportProcessor(repository,
            Validation.buildDefaultValidatorFactory().getValidator());

    private VehicleCsvRow row(int line, String vin, int mileage, String purchase) {
        return new VehicleCsvRow(line, vin, "Volkswagen", "Golf", 2011, mileage, new BigDecimal(purchase), new BigDecimal("6500.00"));
    }

    private Vehicle existing(VehicleStatus status) {
        Vehicle v = new Vehicle();
        v.setVin(VIN);
        v.setBrand("Volkswagen");
        v.setModel("Golf");
        v.setManufactureYear(2011);
        v.setMileageKm(210000);
        v.setPurchasePrice(new BigDecimal("4800.00"));
        v.setTargetResalePrice(new BigDecimal("6500.00"));
        v.setStatus(status);
        return v;
    }

    @Test
    void unknownVin_createsNewVehicleInRepair() {
        when(repository.findByVin(VIN)).thenReturn(Optional.empty());

        Vehicle created = processor.process(row(2, VIN, 210000, "4800.00"));

        assertThat(created.getVin()).isEqualTo(VIN);
        assertThat(created.getStatus()).isEqualTo(VehicleStatus.IN_REPAIR);
        assertThat(created.getPurchasePrice()).isEqualByComparingTo("4800.00");
    }

    @Test
    void knownVinWithDifferentData_isUpdated() {
        Vehicle current = existing(VehicleStatus.READY_FOR_SALE);
        when(repository.findByVin(VIN)).thenReturn(Optional.of(current));

        Vehicle result = processor.process(row(3, VIN, 215000, "4800.00"));

        assertThat(result).isSameAs(current);
        assertThat(result.getMileageKm()).isEqualTo(215000);
        assertThat(result.getStatus()).isEqualTo(VehicleStatus.READY_FOR_SALE);      // статус імпорт не змінює
    }

    @Test
    void knownVinWithSameData_isFilteredOut() {
        when(repository.findByVin(VIN)).thenReturn(Optional.of(existing(VehicleStatus.IN_REPAIR)));

        assertThat(processor.process(row(4, VIN, 210000, "4800.0"))).isNull();       // 4800.0 == 4800.00
    }

    @Test
    void soldVehicleIsNeverChangedByImport() {
        when(repository.findByVin(VIN)).thenReturn(Optional.of(existing(VehicleStatus.SOLD)));

        assertThatThrownBy(() -> processor.process(row(5, VIN, 999999, "4800.00")))
                .isInstanceOfSatisfying(InvalidVehicleRowException.class, e -> {
                    assertThat(e.lineNumber()).isEqualTo(5);
                    assertThat(e.getMessage()).contains("SOLD");
                });
    }

    @Test
    void invalidRowIsRejectedWithRowNumberAndReason() {
        assertThatThrownBy(() -> processor.process(row(6, "SHORT", 1, "10.00")))
                .isInstanceOfSatisfying(InvalidVehicleRowException.class, e -> {
                    assertThat(e.lineNumber()).isEqualTo(6);
                    assertThat(e.getMessage()).contains("VIN must be exactly 17");
                });
        assertThatThrownBy(() -> processor.process(row(7, VIN, 1, "-5.00")))
                .isInstanceOf(InvalidVehicleRowException.class).hasMessageContaining("positive");
        assertThatThrownBy(() -> processor.process(row(8, VIN, -1, "5.00")))
                .isInstanceOf(InvalidVehicleRowException.class).hasMessageContaining("Mileage");
    }

    @Test
    void duplicateVinInSameFile_secondRowRejected_butReprocessingSameRowIsFine() {
        when(repository.findByVin(VIN)).thenReturn(Optional.empty());
        VehicleCsvRow first = row(2, VIN, 1, "10.00");

        assertThat(processor.process(first)).isNotNull();
        assertThat(processor.process(first)).isNotNull();                          // повторна обробка після відкату chunk
        assertThatThrownBy(() -> processor.process(row(9, VIN, 2, "11.00")))
                .isInstanceOfSatisfying(InvalidVehicleRowException.class, e -> {
                    assertThat(e.lineNumber()).isEqualTo(9);
                    assertThat(e.getMessage()).contains("first seen at row 2");
                });
    }
}
