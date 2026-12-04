package com.vagcv.garage.scheduling;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.vagcv.garage.idempotency.IdempotencyService;
import java.lang.reflect.Method;
import java.util.Arrays;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.junit.jupiter.api.Test;
import org.springframework.scheduling.annotation.Scheduled;

/** Єдиний @Scheduled метод захищений ShedLock; розклад і тривалість замка беруться з конфігурації. */
class IdempotencyPurgeJobTest {

    @Test
    void scheduledMethodIsProtectedByShedLock() throws NoSuchMethodException {
        Method method = IdempotencyPurgeJob.class.getMethod("purgeExpiredKeys");

        Scheduled scheduled = method.getAnnotation(Scheduled.class);
        SchedulerLock lock = method.getAnnotation(SchedulerLock.class);

        assertThat(scheduled).as("метод має бути @Scheduled").isNotNull();
        assertThat(scheduled.cron()).isEqualTo("${idempotency.purge.cron}");      // розклад не зашитий у код
        assertThat(lock).as("метод має бути під @SchedulerLock").isNotNull();
        assertThat(lock.name()).isEqualTo("purgeExpiredIdempotencyKeys");
        assertThat(lock.lockAtMostFor()).isEqualTo("${idempotency.purge.lock-at-most-for}");
        assertThat(lock.lockAtLeastFor()).isEqualTo("${idempotency.purge.lock-at-least-for}");
    }

    @Test
    void thereIsExactlyOneScheduledMethod() {
        long scheduledMethods = Arrays.stream(IdempotencyPurgeJob.class.getDeclaredMethods())
                .filter(m -> m.isAnnotationPresent(Scheduled.class)).count();
        assertThat(scheduledMethods).isEqualTo(1);
    }

    @Test
    void jobDelegatesToTheService() {
        IdempotencyService service = mock(IdempotencyService.class);
        when(service.purgeExpired()).thenReturn(3);

        new IdempotencyPurgeJob(service, "fleet-service", "8080").purgeExpiredKeys();

        verify(service).purgeExpired();
    }
}
