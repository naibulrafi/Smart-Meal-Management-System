package com.smartmeal.util;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

import static org.junit.jupiter.api.Assertions.*;

class PasswordHasherTest {
    @Test
    void newHashesUseBcryptAndVerify() {
        String hash = PasswordHasher.hash("a-strong-test-password");
        assertTrue(hash.startsWith("$2a$") || hash.startsWith("$2b$"));
        assertTrue(PasswordHasher.matches("a-strong-test-password", hash));
        assertFalse(PasswordHasher.matches("wrong-password", hash));
        assertFalse(PasswordHasher.needsUpgrade(hash));
    }

    @Test
    void legacySha256HashesRemainValidAndAreMarkedForUpgrade() throws Exception {
        byte[] digest = MessageDigest.getInstance("SHA-256")
                .digest("legacy-password".getBytes(StandardCharsets.UTF_8));
        StringBuilder legacy = new StringBuilder();
        for (byte b : digest) legacy.append(String.format("%02x", b));
        assertTrue(PasswordHasher.matches("legacy-password", legacy.toString()));
        assertTrue(PasswordHasher.needsUpgrade(legacy.toString()));
    }
}
