package com.vagcv.garage.audit;

import static org.assertj.core.api.Assertions.assertThat;

import com.vagcv.garage.domain.FleetSnapshot;
import com.vagcv.garage.domain.RepairReminder;
import com.vagcv.garage.domain.Vehicle;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.temporal.TemporalAccessor;
import java.util.List;
import org.hibernate.envers.Audited;
import org.hibernate.envers.NotAudited;
import org.junit.jupiter.api.Test;
import org.springframework.data.annotation.CreatedBy;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedBy;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

/** П.1: усі три сутності успадковують поля аудиту; п.4: Envers бачить Vehicle, а updatedAt виключено. */
class AuditableEntitiesTest {

    @Test
    void allThreeEntitiesAreAuditable() {
        for (Class<?> entity : List.of(Vehicle.class, RepairReminder.class, FleetSnapshot.class)) {
            assertThat(AuditableEntity.class).as(entity.getSimpleName()).isAssignableFrom(entity);
        }
    }

    @Test
    void auditFieldsAreMarkedForSpringDataAuditing() throws Exception {
        assertThat(AuditableEntity.class.getDeclaredField("createdAt").isAnnotationPresent(CreatedDate.class)).isTrue();
        assertThat(AuditableEntity.class.getDeclaredField("createdBy").isAnnotationPresent(CreatedBy.class)).isTrue();
        assertThat(AuditableEntity.class.getDeclaredField("updatedAt").isAnnotationPresent(LastModifiedDate.class)).isTrue();
        assertThat(AuditableEntity.class.getDeclaredField("updatedBy").isAnnotationPresent(LastModifiedBy.class)).isTrue();
        assertThat(AuditableEntity.class.getAnnotation(jakarta.persistence.EntityListeners.class).value())
                .containsExactly(AuditingEntityListener.class);
    }

    @Test
    void vehicleIsAudited_updatedAtIsNot() throws Exception {
        assertThat(Vehicle.class.isAnnotationPresent(Audited.class)).isTrue();
        assertThat(AuditableEntity.class.getDeclaredField("updatedAt").isAnnotationPresent(NotAudited.class)).isTrue();
        assertThat(AuditableEntity.class.getDeclaredField("updatedBy").isAnnotationPresent(NotAudited.class)).isFalse();
    }

    @Test
    void auditTimeComesFromTheApplicationClock() {
        Instant fixed = Instant.parse("2026-12-04T10:15:30Z");
        var provider = new AuditingConfig().auditDateTimeProvider(Clock.fixed(fixed, ZoneOffset.UTC));

        assertThat(provider.getNow()).contains((TemporalAccessor) fixed);
    }
}
