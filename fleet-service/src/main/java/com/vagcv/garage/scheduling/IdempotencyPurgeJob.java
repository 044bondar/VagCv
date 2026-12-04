package com.vagcv.garage.scheduling;

import com.vagcv.garage.idempotency.IdempotencyService;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * ЄДИНИЙ @Scheduled метод ЛР 10: прибирання прострочених ключів ідемпотентності (старших за idempotency.ttl).
 * Розклад і тривалість замка беруться з application.yml.
 *
 * @SchedulerLock: з усіх запущених екземплярів сервісу метод виконається лише на ОДНОМУ за один "тік".
 *  lockAtMostFor  - страховка: якщо екземпляр з замком впаде, замок сам зніметься через цей час;
 *  lockAtLeastFor - замок тримається щонайменше цей час, навіть якщо метод завершився миттєво
 *                   (щоб "повільніший" екземпляр не запустив той самий тік ще раз).
 */
@Component
public class IdempotencyPurgeJob {

    private static final Logger log = LoggerFactory.getLogger(IdempotencyPurgeJob.class);

    private final IdempotencyService idempotency;
    private final String instanceId;

    public IdempotencyPurgeJob(IdempotencyService idempotency,
                               @Value("${spring.application.name}") String application,
                               @Value("${server.port:8080}") String port) {
        this.idempotency = idempotency;
        this.instanceId = application + ":" + port;      // за портом видно, який саме екземпляр виконав завдання
    }

    @Scheduled(cron = "${idempotency.purge.cron}")
    @SchedulerLock(name = "purgeExpiredIdempotencyKeys",
            lockAtMostFor = "${idempotency.purge.lock-at-most-for}",
            lockAtLeastFor = "${idempotency.purge.lock-at-least-for}")
    public void purgeExpiredKeys() {
        int removed = idempotency.purgeExpired();
        log.info("[{}] SCHEDULED purge executed on this instance: removed {} expired idempotency keys", instanceId, removed);
    }
}
