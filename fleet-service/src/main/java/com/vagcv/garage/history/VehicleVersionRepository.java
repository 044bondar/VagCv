package com.vagcv.garage.history;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Читає версії, які пише тригер trg_vehicle_versioning, та викликає SQL-функцію fn_vehicle_at(). */
@Repository
public class VehicleVersionRepository {

    private static final String COLUMNS = "vehicle_id, version_no, operation, valid_from, changed_by, db_user, vin, brand, "
            + "model, manufacture_year, mileage_km, purchase_price, target_resale_price, status";

    private final JdbcClient jdbc;

    public VehicleVersionRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public List<VehicleVersionDto> findAll(long vehicleId) {
        return jdbc.sql("SELECT " + COLUMNS + " FROM vehicle_versions WHERE vehicle_id = :id ORDER BY version_no")
                .param("id", vehicleId)
                .query(VehicleVersionRepository::map)
                .list();
    }

    /** Стан авто на момент {@code at} - рахує функція БД fn_vehicle_at(vehicle_id, timestamptz). */
    public Optional<VehicleVersionDto> findAt(long vehicleId, OffsetDateTime at) {
        return jdbc.sql("SELECT " + COLUMNS + " FROM fn_vehicle_at(:id, :at)")
                .param("id", vehicleId)
                .param("at", at)
                .query(VehicleVersionRepository::map)
                .optional();
    }

    private static VehicleVersionDto map(java.sql.ResultSet rs, int row) throws java.sql.SQLException {
        return new VehicleVersionDto(
                rs.getLong("vehicle_id"), rs.getInt("version_no"), rs.getString("operation"),
                rs.getObject("valid_from", OffsetDateTime.class), rs.getString("changed_by"), rs.getString("db_user"),
                rs.getString("vin"), rs.getString("brand"), rs.getString("model"),
                rs.getInt("manufacture_year"), rs.getInt("mileage_km"),
                rs.getBigDecimal("purchase_price"), rs.getBigDecimal("target_resale_price"), rs.getString("status"));
    }
}
