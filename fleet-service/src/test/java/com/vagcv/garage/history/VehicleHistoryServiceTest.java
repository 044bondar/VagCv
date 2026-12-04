package com.vagcv.garage.history;

import static org.assertj.core.api.Assertions.assertThat;

import com.vagcv.garage.audit.AuditRevision;
import com.vagcv.garage.domain.Vehicle;
import com.vagcv.garage.domain.VehicleStatus;
import java.math.BigDecimal;
import org.hibernate.envers.RevisionType;
import org.junit.jupiter.api.Test;

class VehicleHistoryServiceTest {

    private Vehicle car(int mileage, String price, VehicleStatus status) {
        Vehicle v = new Vehicle();
        v.setVin("WVWZZZ1KZAW200001");
        v.setBrand("Volkswagen");
        v.setModel("Golf");
        v.setManufactureYear(2011);
        v.setMileageKm(mileage);
        v.setPurchasePrice(new BigDecimal(price));
        v.setTargetResalePrice(new BigDecimal("6500.00"));
        v.setStatus(status);
        return v;
    }

    private AuditRevision revision(long id, String user) {
        AuditRevision r = new AuditRevision();
        r.setId(id);
        r.setTimestamp(1_700_000_000_000L);
        r.setUsername(user);
        return r;
    }

    @Test
    void listsOnlyFieldsThatChanged() {
        Vehicle before = car(210000, "4800.00", VehicleStatus.IN_REPAIR);
        Vehicle after = car(212500, "4800.0", VehicleStatus.READY_FOR_SALE);   // 4800.0 == 4800.00 за значенням

        var dto = VehicleHistoryService.toDto(after, revision(7, "admin_user"), RevisionType.MOD, before);

        assertThat(dto.changedFields()).containsExactlyInAnyOrder("mileageKm", "status");
        assertThat(dto.changedBy()).isEqualTo("admin_user");
        assertThat(dto.revision()).isEqualTo(7);
        assertThat(dto.operation()).isEqualTo("MOD");
        assertThat(dto.changedAt().toEpochMilli()).isEqualTo(1_700_000_000_000L);
    }

    @Test
    void firstRevisionIsMarkedAsCreated() {
        var dto = VehicleHistoryService.toDto(car(1, "1.00", VehicleStatus.IN_REPAIR), revision(1, "mechanic_user"),
                RevisionType.ADD, null);

        assertThat(dto.operation()).isEqualTo("ADD");
        assertThat(dto.changedFields()).containsExactly("(created)");
    }

    @Test
    void deletedRevisionHasNoFieldsAndKeepsAuthor() {
        Vehicle tombstone = new Vehicle();
        var dto = VehicleHistoryService.toDto(tombstone, revision(9, "admin_user"), RevisionType.DEL,
                car(1, "1.00", VehicleStatus.IN_REPAIR));

        assertThat(dto.operation()).isEqualTo("DEL");
        assertThat(dto.changedBy()).isEqualTo("admin_user");
        assertThat(dto.changedFields()).isEmpty();
        assertThat(dto.mileageKm()).isNull();
    }
}
