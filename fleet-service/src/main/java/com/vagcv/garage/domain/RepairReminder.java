package com.vagcv.garage.domain;

import com.vagcv.garage.audit.AuditableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDate;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Нагадування "авто надто довго в ремонті". Унікальне на (vehicle_id, reminder_date). */
@Entity
@Table(name = "repair_reminders")
@Getter
@Setter
@NoArgsConstructor
public class RepairReminder extends AuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "vehicle_id", nullable = false)
    private Long vehicleId;

    @Column(name = "reminder_date", nullable = false)
    private LocalDate reminderDate;

    @Column(name = "days_in_repair", nullable = false)
    private int daysInRepair;

    public static RepairReminder of(Long vehicleId, LocalDate date, int daysInRepair) {
        RepairReminder r = new RepairReminder();
        r.vehicleId = vehicleId;
        r.reminderDate = date;
        r.daysInRepair = daysInRepair;
        return r;
    }
}
