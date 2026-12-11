package com.smartmeal.util;

import java.security.MessageDigest;
import java.nio.charset.StandardCharsets;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

/** Adaptive password hashing with transparent upgrade from legacy SHA-256 hashes. */
public final class PasswordHasher {
    private static final BCryptPasswordEncoder BCRYPT = new BCryptPasswordEncoder(12);

    private PasswordHasher() {}

    public static String hash(String rawPassword) {
        if (rawPassword == null) throw new IllegalArgumentException("Password must not be null");
        return BCRYPT.encode(rawPassword);
    }

    public static boolean matches(String rawPassword, String existingHash) {
        if (rawPassword == null || existingHash == null) return false;
        if (isBcrypt(existingHash)) {
            try { return BCRYPT.matches(rawPassword, existingHash); }
            catch (IllegalArgumentException ex) { return false; }
        }
        // Backward compatibility for accounts created before BCrypt was enabled.
        return MessageDigest.isEqual(legacySha256(rawPassword).getBytes(StandardCharsets.US_ASCII),
                existingHash.getBytes(StandardCharsets.US_ASCII));
    }

    public static boolean needsUpgrade(String existingHash) {
        return existingHash == null || !isBcrypt(existingHash);
    }

    private static boolean isBcrypt(String value) {
        return value.startsWith("$2a$") || value.startsWith("$2b$") || value.startsWith("$2y$");
    }

    private static String legacySha256(String rawPassword) {
        try {
            byte[] bytes = MessageDigest.getInstance("SHA-256").digest(rawPassword.getBytes(StandardCharsets.UTF_8));
            StringBuilder out = new StringBuilder(bytes.length * 2);
            for (byte b : bytes) out.append(String.format("%02x", b));
            return out.toString();
        } catch (Exception ex) {
            throw new IllegalStateException("SHA-256 unavailable", ex);
        }
    }
}
