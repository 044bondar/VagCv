package com.vagcv.garage.audit;

import jakarta.persistence.Column;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.MappedSuperclass;
import java.time.Instant;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.envers.Audited;
import org.hibernate.envers.NotAudited;
import org.springframework.data.annotation.CreatedBy;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedBy;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

/**
 * ЛР 11: спільні поля аудиту для трьох сутностей (Vehicle, RepairReminder, FleetSnapshot).
 * Значення виставляє Spring Data (AuditingEntityListener) під час INSERT/UPDATE - сервіси їх не чіпають.
 *
 * Хто: {@link CurrentAuditor} (SecurityContext). Коли: Clock через DateTimeProvider ({@link AuditingConfig}).
 *
 * @Audited на суперкласі: у таблицю історії Envers потрапляють і ці поля (для Vehicle).
 * updatedAt - @NotAudited: це "шум" - значення завжди дорівнює часу ревізії, який Envers
 * і так зберігає в REVINFO (REVTSTMP), тож дублювати його в кожному рядку історії немає сенсу.
 */
@MappedSuperclass
@EntityListeners(AuditingEntityListener.class)
@Audited
@Getter
@Setter
public abstract class AuditableEntity {

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @CreatedBy
    @Column(name = "created_by", nullable = false, updatable = false, length = 100)
    private String createdBy;

    @NotAudited
    @LastModifiedDate
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @LastModifiedBy
    @Column(name = "updated_by", nullable = false, length = 100)
    private String updatedBy;
}
