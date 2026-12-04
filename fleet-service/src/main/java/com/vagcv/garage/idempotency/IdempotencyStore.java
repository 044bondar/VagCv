package com.vagcv.garage.idempotency;

import java.time.Instant;
import java.util.Optional;

/** Сховище ключів ідемпотентності. Ключ унікальний у парі (користувач, ключ). */
public interface IdempotencyStore {

    /** Атомарно «захопити» ключ. true - ключ наш (запит обробляємо); false - запис уже існує (чужий або завершений). */
    boolean tryClaim(String username, String key, String requestHash, Instant now);

    Optional<Entry> find(String username, String key);

    /** Зберегти відповідь на завершений запит. */
    void complete(String username, String key, int responseStatus, String responseBody);

    /** Зняти захоплення (запит завершився помилкою, повтор дозволений). */
    void release(String username, String key);

    /** Видалити записи, створені раніше за поріг. Повертає кількість видалених. */
    int purgeCreatedBefore(Instant threshold);

    record Entry(String requestHash, boolean completed, int responseStatus, String responseBody) {
    }
}
