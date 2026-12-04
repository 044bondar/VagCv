package com.vagcv.garage.batch;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.springframework.batch.item.file.FlatFileParseException;

class VehicleCsvLineMapperTest {

    private final VehicleCsvLineMapper mapper = new VehicleCsvLineMapper();

    @Test
    void parsesRowAndKeepsLineNumber() {
        VehicleCsvRow row = mapper.mapLine(" wvwzzz1kzaw200001 ,Volkswagen,Golf,2011,210000,4800.00,6500.50", 7);

        assertThat(row.lineNumber()).isEqualTo(7);
        assertThat(row.vin()).isEqualTo("WVWZZZ1KZAW200001");        // обрізано і приведено до верхнього регістру
        assertThat(row.manufactureYear()).isEqualTo(2011);
        assertThat(row.targetResalePrice()).isEqualByComparingTo(new BigDecimal("6500.50"));
    }

    @Test
    void notANumber_reportsLineNumber() {
        assertThatThrownBy(() -> mapper.mapLine("WVWZZZ1KZAW200001,VW,Golf,abc,1,1.00,2.00", 5))
                .isInstanceOfSatisfying(FlatFileParseException.class, e -> {
                    assertThat(e.getLineNumber()).isEqualTo(5);
                    assertThat(e.getMessage()).contains("malformed row");
                });
    }

    @Test
    void wrongNumberOfColumns_isParseError() {
        assertThatThrownBy(() -> mapper.mapLine("WVWZZZ1KZAW200001,VW,Golf,2011,1", 9))
                .isInstanceOfSatisfying(FlatFileParseException.class, e -> assertThat(e.getLineNumber()).isEqualTo(9));
    }
}
