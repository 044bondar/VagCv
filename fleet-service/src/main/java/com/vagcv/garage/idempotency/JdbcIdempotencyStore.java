package com.vagcv.garage.idempotency;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * Реалізація на JdbcTemplate. Атомарність захоплення дає унікальне обмеження (username, idem_key)
 * разом з INSERT ... ON CONFLICT DO NOTHING: з двох одночасних запитів з однаковим ключем вставка вдасться лише одному.
 * Кожна операція виконується у власній короткій транзакції (автокоміт), а не в транзакції бізнес-дії.
 */
@Repository
public class JdbcIdempotencyStore implements IdempotencyStore {

    private static final String COMPLETED = "COMPLETED";
    private static final String IN_PROGRESS = "IN_PROGRESS";

    private final JdbcTemplate jdbc;

    public JdbcIdempotencyStore(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public boolean tryClaim(String username, String key, String requestHash, Instant now) {
        int inserted = jdbc.update(
                "INSERT INTO idempotency_keys (username, idem_key, request_hash, status, created_at) "
                        + "VALUES (?, ?, ?, ?, ?) ON CONFLICT (username, idem_key) DO NOTHING",
                username, key, requestHash, IN_PROGRESS, Timestamp.from(now));
        return inserted == 1;
    }

    @Override
    public Optional<Entry> find(String username, String key) {
        return jdbc.query(
                "SELECT request_hash, status, response_status, response_body FROM idempotency_keys "
                        + "WHERE username = ? AND idem_key = ?",
                (rs, i) -> new Entry(rs.getString("request_hash"), COMPLETED.equals(rs.getString("status")),
                        rs.getInt("response_status"), rs.getString("response_body")),
                username, key).stream().findFirst();
    }

    @Override
    public void complete(String username, String key, int responseStatus, String responseBody) {
        jdbc.update("UPDATE idempotency_keys SET status = ?, response_status = ?, response_body = ? "
                + "WHERE username = ? AND idem_key = ?", COMPLETED, responseStatus, responseBody, username, key);
    }

    @Override
    public void release(String username, String key) {
        jdbc.update("DELETE FROM idempotency_keys WHERE username = ? AND idem_key = ? AND status = ?",
                username, key, IN_PROGRESS);
    }

    @Override
    public int purgeCreatedBefore(Instant threshold) {
        return jdbc.update("DELETE FROM idempotency_keys WHERE created_at < ?", Timestamp.from(threshold));
    }
}
