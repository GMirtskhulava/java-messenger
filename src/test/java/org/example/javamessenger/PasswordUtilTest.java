package org.example.javamessenger;

import org.example.javamessenger.security.PasswordUtil;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PasswordUtilTest {
    @Test
    void hashesAndVerifiesPassword() {
        String firstHash = PasswordUtil.hash("Messenger123");
        String secondHash = PasswordUtil.hash("Messenger123");

        assertTrue(PasswordUtil.verify("Messenger123", firstHash));
        assertFalse(PasswordUtil.verify("wrong-password", firstHash));
        assertNotEquals(firstHash, secondHash, "Every password should use a new random salt");
    }

    @Test
    void rejectsMalformedStoredHash() {
        assertFalse(PasswordUtil.verify("password", "not-a-password-hash"));
        assertFalse(PasswordUtil.verify("password", null));
    }
}
