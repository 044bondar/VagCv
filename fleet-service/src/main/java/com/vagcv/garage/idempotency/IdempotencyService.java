package com.vagcv.garage.idempotency;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.util.HexFormat;
import java.util.Optional;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

/**
 * Ідемпотентне виконання дії за заголовком Idempotency-Key.
 *
 *  - без ключа                       -> звичайне виконання, нічого не зберігається;
 *  - перший запит (user, key)        -> захоплюємо ключ, виконуємо дію, зберігаємо відповідь;
 *  - повтор з тим самим (user, key)  -> повертаємо ЗБЕРЕЖЕНУ відповідь, дію повторно НЕ виконуємо;
 *  - той самий ключ, інше тіло       -> 422;  ключ ще обробляється іншим запитом -> 409;
 *  - дія кинула виняток (у т.ч. 5xx) -> відповідь НЕ зберігається, захоплення знімається, клієнт може повторити.
 * Ключ прив'язаний до користувача: однаковий ключ від двох користувачів - два незалежні запити.
 */
@Service
public class IdempotencyService {

    private static final Logger log = LoggerFactory.getLogger(IdempotencyService.class);
    private static final int MAX_KEY_LENGTH = 255;
    private static final int CLAIM_ATTEMPTS = 3;

    private final IdempotencyStore store;
    private final ObjectMapper mapper;
    private final Clock clock;
    private final IdempotencyProperties properties;

    public IdempotencyService(IdempotencyStore store, ObjectMapper mapper, Clock clock, IdempotencyProperties properties) {
        this.store = store;
        this.mapper = mapper;
        this.clock = clock;
        this.properties = properties;
    }

    /** @param successStatus HTTP-статус, з яким відповідь віддається (і зберігається) при успіху */
    public <T> Result<T> execute(String username, String key, Object request, Class<T> responseType,
                                 int successStatus, Supplier<T> action) {
        if (key == null) {
            return new Result<>(successStatus, action.get(), false);          // звичайний режим
        }
        validate(key);
        String hash = hash(request);

        for (int attempt = 0; attempt < CLAIM_ATTEMPTS; attempt++) {
            if (store.tryClaim(username, key, hash, clock.instant())) {
                return runAndRemember(username, key, successStatus, action);
            }
            Optional<IdempotencyStore.Entry> existing = store.find(username, key);
            if (existing.isPresent()) {
                return replay(existing.get(), hash, responseType);
            }
            // запис зник між перевірками (перший запит завершився помилкою і зняв захоплення) - пробуємо захопити знову
        }
        throw new IdempotencyException(HttpStatus.CONFLICT, "Idempotency key is busy, retry the request");
    }

    /** Для запланованого завдання: видалити ключі, старші за idempotency.ttl. */
    public int purgeExpired() {
        return store.purgeCreatedBefore(clock.instant().minus(properties.getTtl()));
    }

    private <T> Result<T> runAndRemember(String username, String key, int successStatus, Supplier<T> action) {
        T body;
        try {
            body = action.get();
        } catch (RuntimeException | Error e) {
            store.release(username, key);          // помилка (4xx/5xx) не зберігається: клієнт може повторити
            throw e;
        }
        try {
            store.complete(username, key, successStatus, serialize(body));
        } catch (RuntimeException e) {
            // Об'єкт уже створено. Відповідь віддаємо клієнтові; запис залишиться IN_PROGRESS до видалення за TTL.
            log.error("Idempotency: could not store the response for key '{}' (user '{}')", key, username, e);
        }
        return new Result<>(successStatus, body, false);
    }

    private <T> Result<T> replay(IdempotencyStore.Entry entry, String hash, Class<T> responseType) {
        if (!entry.requestHash().equals(hash)) {
            throw new IdempotencyException(HttpStatus.UNPROCESSABLE_ENTITY,
                    "Idempotency-Key was already used with a different request body");
        }
        if (!entry.completed()) {
            throw new IdempotencyException(HttpStatus.CONFLICT,
                    "A request with this Idempotency-Key is still being processed");
        }
        try {
            return new Result<>(entry.responseStatus(), mapper.readValue(entry.responseBody(), responseType), true);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Stored idempotent response cannot be read", e);
        }
    }

    private static void validate(String key) {
        if (key.isBlank() || key.length() > MAX_KEY_LENGTH) {
            throw new IdempotencyException(HttpStatus.BAD_REQUEST,
                    "Idempotency-Key must be 1-" + MAX_KEY_LENGTH + " characters");
        }
    }

    private String serialize(Object value) {
        try {
            return mapper.writeValueAsString(value);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Cannot serialize response", e);
        }
    }

    private String hash(Object request) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(serialize(request).getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Результат: статус, тіло та ознака "це збережена відповідь". */
    public record Result<T>(int status, T body, boolean replayed) {
    }
}
