package com.vagcv.garage.history;

import com.vagcv.garage.audit.AuditRevision;
import com.vagcv.garage.domain.Vehicle;
import com.vagcv.garage.exception.NotFoundException;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import org.hibernate.envers.AuditReaderFactory;
import org.hibernate.envers.RevisionType;
import org.hibernate.envers.query.AuditEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Читає історію змін авто з таблиць Envers (vehicles_aud + revinfo). */
@Service
public class VehicleHistoryService {

    @PersistenceContext
    private EntityManager em;

    @PreAuthorize("hasRole('ADMIN')")   // другий рівень захисту поверх правила /api/admin/** у SecurityFilterChain
    @Transactional(readOnly = true)
    @SuppressWarnings("unchecked")
    public List<VehicleRevisionDto> history(Long vehicleId) {
        List<Object[]> rows = AuditReaderFactory.get(em).createQuery()
                .forRevisionsOfEntity(Vehicle.class, false, true)     // [сутність, ревізія, тип]
                .add(AuditEntity.id().eq(vehicleId))
                .addOrder(AuditEntity.revisionNumber().asc())
                .getResultList();

        if (rows.isEmpty()) {
            throw new NotFoundException("No history for vehicle " + vehicleId);
        }
        List<VehicleRevisionDto> result = new ArrayList<>();
        Vehicle previous = null;
        for (Object[] row : rows) {
            Vehicle snapshot = (Vehicle) row[0];
            AuditRevision revision = (AuditRevision) row[1];
            RevisionType type = (RevisionType) row[2];
            result.add(toDto(snapshot, revision, type, previous));
            previous = type == RevisionType.DEL ? null : snapshot;
        }
        return result;
    }

    static VehicleRevisionDto toDto(Vehicle s, AuditRevision rev, RevisionType type, Vehicle previous) {
        boolean deleted = type == RevisionType.DEL;
        return new VehicleRevisionDto(
                rev.getId(), type.name(), Instant.ofEpochMilli(rev.getTimestamp()), rev.getUsername(),
                changedFields(s, previous, deleted),
                s.getVin(), s.getBrand(), s.getModel(),
                deleted ? null : s.getManufactureYear(), deleted ? null : s.getMileageKm(),
                s.getPurchasePrice(), s.getTargetResalePrice(),
                s.getStatus() == null ? null : s.getStatus().name());
    }

    static List<String> changedFields(Vehicle now, Vehicle before, boolean deleted) {
        if (deleted) {
            return List.of();
        }
        List<String> changed = new ArrayList<>();
        if (before == null) {
            return List.of("(created)");
        }
        compare(changed, "vin", before.getVin(), now.getVin());
        compare(changed, "brand", before.getBrand(), now.getBrand());
        compare(changed, "model", before.getModel(), now.getModel());
        compare(changed, "manufactureYear", before.getManufactureYear(), now.getManufactureYear());
        compare(changed, "mileageKm", before.getMileageKm(), now.getMileageKm());
        compare(changed, "purchasePrice", before.getPurchasePrice(), now.getPurchasePrice());
        compare(changed, "targetResalePrice", before.getTargetResalePrice(), now.getTargetResalePrice());
        compare(changed, "status", before.getStatus(), now.getStatus());
        return changed;
    }

    private static void compare(List<String> changed, String name, Object before, Object now) {
        boolean same = (before instanceof java.math.BigDecimal b && now instanceof java.math.BigDecimal n)
                ? b.compareTo(n) == 0
                : Objects.equals(before, now);
        if (!same) {
            changed.add(name);
        }
    }
}
