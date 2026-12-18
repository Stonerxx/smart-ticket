package com.cst3492.ticket.auth;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PasswordHasherTest {

    private final PasswordHasher hasher = new PasswordHasher();

    @Test
    void hashesAndVerifiesPassword() {
        String hash = hasher.hash("correct horse battery staple");

        assertNotEquals("correct horse battery staple", hash);
        assertTrue(hash.startsWith("pbkdf2_sha256$"));
        assertTrue(hasher.verify("correct horse battery staple", hash));
        assertFalse(hasher.verify("wrong password", hash));
    }

    @Test
    void usesANewSaltForEachHash() {
        assertNotEquals(hasher.hash("same password"), hasher.hash("same password"));
    }

    @Test
    void rejectsMalformedHashes() {
        assertFalse(hasher.verify("password", "not-a-password-hash"));
        assertFalse(hasher.verify("password", "pbkdf2_sha256$not-a-number$salt$hash"));
        assertFalse(hasher.verify("password", null));
    }
}
