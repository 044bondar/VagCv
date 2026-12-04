package com.vagcv.garage.idempotency;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

/** Логіка ключа ідемпотентності на пам'яттєвому сховищі (без БД). */
class IdempotencyServiceTest {

    record Req(String vin) {
    }

    record Created(long id, String vin) {
    }

    /** Те саме, що робить унікальне обмеження в БД: putIfAbsent атомарний. */
    static class InMemoryStore implements IdempotencyStore {
        record Row(String hash, boolean completed, int status, String body, Instant createdAt) {
        }

        final Map<String, Row> rows = new ConcurrentHashMap<>();

        private static String id(String user, String key) {
            return user + "|" + key;
        }

        @Override
        public boolean tryClaim(String username, String key, String requestHash, Instant now) {
            return rows.putIfAbsent(id(username, key), new Row(requestHash, false, 0, null, now)) == null;
        }

        @Override
        public Optional<Entry> find(String username, String key) {
            return Optional.ofNullable(rows.get(id(username, key)))
                    .map(r -> new Entry(r.hash(), r.completed(), r.status(), r.body()));
        }

        @Override
        public void complete(String username, String key, int responseStatus, String responseBody) {
            rows.computeIfPresent(id(username, key),
                    (k, r) -> new Row(r.hash(), true, responseStatus, responseBody, r.createdAt()));
        }

        @Override
        public void release(String username, String key) {
            rows.computeIfPresent(id(username, key), (k, r) -> r.completed() ? r : null);
        }

        @Override
        public int purgeCreatedBefore(Instant threshold) {
            int before = rows.size();
            rows.values().removeIf(r -> r.createdAt().isBefore(threshold));
            return before - rows.size();
        }
    }

    private static final Instant NOW = Instant.parse("2026-12-04T12:00:00Z");

    private final InMemoryStore store = new InMemoryStore();
    private final IdempotencyService service = new IdempotencyService(store,
            new ObjectMapper().findAndRegisterModules(), Clock.fixed(NOW, ZoneOffset.UTC), new IdempotencyProperties());
    private final AtomicInteger created = new AtomicInteger();

    private Created createVehicle(String vin) {
        return new Created(created.incrementAndGet(), vin);
    }

    private IdempotencyService.Result<Created> call(String user, String key, String vin) {
        return service.execute(user, key, new Req(vin), Created.class, 201, () -> createVehicle(vin));
    }

    @Test
    void withoutKeyEveryRequestRunsNormally() {
        var first = call("admin", null, "V1");
        var second = call("admin", null, "V1");

        assertThat(created.get()).isEqualTo(2);
        assertThat(first.replayed()).isFalse();
        assertThat(second.body().id()).isNotEqualTo(first.body().id());
        assertThat(store.rows).isEmpty();                       // нічого не зберігається
    }

    @Test
    void repeatedRequestWithSameKeyReturnsStoredResponseAndDoesNotCreateTwice() {
        var first = call("admin", "key-1", "V1");
        var second = call("admin", "key-1", "V1");

        assertThat(created.get()).isEqualTo(1);                 // дія виконалась ОДИН раз
        assertThat(first.replayed()).isFalse();
        assertThat(second.replayed()).isTrue();
        assertThat(second.status()).isEqualTo(201);
        assertThat(second.body()).isEqualTo(first.body());      // та сама відповідь
    }

    @Test
    void sameKeyFromDifferentUsersIsTwoSeparateRequests() {
        var admin = call("admin", "key-1", "V1");
        var mechanic = call("mechanic", "key-1", "V1");

        assertThat(created.get()).isEqualTo(2);
        assertThat(mechanic.replayed()).isFalse();
        assertThat(mechanic.body().id()).isNotEqualTo(admin.body().id());
    }

    @Test
    void sameKeyWithDifferentBodyIsRejectedWith422() {
        call("admin", "key-1", "V1");

        assertThatThrownBy(() -> call("admin", "key-1", "V2"))
                .isInstanceOfSatisfying(IdempotencyException.class,
                        e -> assertThat(e.status()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY));
        assertThat(created.get()).isEqualTo(1);
    }

    @Test
    void failedRequestIsNotStoredSoTheClientCanRetry() {
        assertThatThrownBy(() -> service.execute("admin", "key-1", new Req("V1"), Created.class, 201, () -> {
            throw new IllegalStateException("500: database is down");
        })).isInstanceOf(IllegalStateException.class);
        assertThat(store.rows).as("відповідь 5xx не зберігається, захоплення знято").isEmpty();

        var retry = call("admin", "key-1", "V1");               // той самий ключ тепер виконується по-справжньому

        assertThat(retry.replayed()).isFalse();
        assertThat(created.get()).isEqualTo(1);
    }

    @Test
    void requestWhileSameKeyIsStillBeingProcessedGets409() {
        AtomicReference<Throwable> concurrent = new AtomicReference<>();

        service.execute("admin", "key-1", new Req("V1"), Created.class, 201, () -> {
            // поки перший запит ще виконується, надходить такий самий
            try {
                call("admin", "key-1", "V1");
            } catch (IdempotencyException e) {
                concurrent.set(e);
            }
            return createVehicle("V1");
        });

        assertThat(concurrent.get()).isInstanceOfSatisfying(IdempotencyException.class,
                e -> assertThat(e.status()).isEqualTo(HttpStatus.CONFLICT));
        assertThat(created.get()).isEqualTo(1);
    }

    @Test
    void blankOrTooLongKeyIsRejectedWith400() {
        assertThatThrownBy(() -> call("admin", "  ", "V1")).isInstanceOfSatisfying(IdempotencyException.class,
                e -> assertThat(e.status()).isEqualTo(HttpStatus.BAD_REQUEST));
        assertThatThrownBy(() -> call("admin", "k".repeat(256), "V1")).isInstanceOfSatisfying(IdempotencyException.class,
                e -> assertThat(e.status()).isEqualTo(HttpStatus.BAD_REQUEST));
        assertThat(created.get()).isZero();
    }

    @Test
    void purgeRemovesOnlyExpiredKeys() {
        store.tryClaim("admin", "old", "h", NOW.minus(Duration.ofHours(25)));      // ttl за замовчуванням 24 год
        store.tryClaim("admin", "fresh", "h", NOW.minus(Duration.ofHours(1)));

        int removed = service.purgeExpired();

        assertThat(removed).isEqualTo(1);
        assertThat(store.find("admin", "old")).isEmpty();
        assertThat(store.find("admin", "fresh")).isPresent();
    }
}
