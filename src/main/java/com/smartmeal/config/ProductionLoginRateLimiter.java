package com.smartmeal.config;

import jakarta.annotation.PostConstruct;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.sql.Timestamp;
import java.util.HexFormat;

/** PostgreSQL-backed login throttling shared across serverless instances. */
@Component
@Profile("prod")
public class ProductionLoginRateLimiter {
    private final JdbcTemplate jdbc;

    public ProductionLoginRateLimiter(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    @PostConstruct
    void createTable() {
        jdbc.execute("""
            CREATE TABLE IF NOT EXISTS meal_login_attempts (
                login_key VARCHAR(64) PRIMARY KEY,
                window_started TIMESTAMP NOT NULL,
                attempts INTEGER NOT NULL,
                blocked_until TIMESTAMP NULL
            )
            """);
    }

    public boolean isBlocked(String username, String clientAddress) {
        Timestamp until = jdbc.query("SELECT blocked_until FROM meal_login_attempts WHERE login_key = ?",
                rs -> rs.next() ? rs.getTimestamp(1) : null, key(username, clientAddress));
        return until != null && until.getTime() > System.currentTimeMillis();
    }

    public void failed(String username, String clientAddress) {
        // Keep this small operational table bounded over time.
        jdbc.update("DELETE FROM meal_login_attempts WHERE window_started < CURRENT_TIMESTAMP - INTERVAL '1 day'");
        jdbc.update("""
            INSERT INTO meal_login_attempts(login_key, window_started, attempts, blocked_until)
            VALUES (?, CURRENT_TIMESTAMP, 1, NULL)
            ON CONFLICT (login_key) DO UPDATE SET
              attempts = CASE
                WHEN meal_login_attempts.window_started < CURRENT_TIMESTAMP - INTERVAL '15 minutes' THEN 1
                ELSE meal_login_attempts.attempts + 1 END,
              window_started = CASE
                WHEN meal_login_attempts.window_started < CURRENT_TIMESTAMP - INTERVAL '15 minutes' THEN CURRENT_TIMESTAMP
                ELSE meal_login_attempts.window_started END,
              blocked_until = CASE
                WHEN (CASE
                  WHEN meal_login_attempts.window_started < CURRENT_TIMESTAMP - INTERVAL '15 minutes' THEN 1
                  ELSE meal_login_attempts.attempts + 1 END) >= 5
                THEN CURRENT_TIMESTAMP + INTERVAL '15 minutes' ELSE NULL END
            """, key(username, clientAddress));
    }

    public void succeeded(String username, String clientAddress) {
        jdbc.update("DELETE FROM meal_login_attempts WHERE login_key = ?", key(username, clientAddress));
    }

    private String key(String username, String address) {
        String raw = (username == null ? "" : username.trim().toLowerCase()) + "|" +
                (address == null ? "unknown" : address);
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(raw.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) { throw new IllegalStateException(e); }
    }
}
