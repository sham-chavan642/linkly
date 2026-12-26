package com.smarturl.security;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class JwtServiceTest {
    private final JwtService service = new JwtService("s".repeat(48), 60_000);

    @Test
    void tokenIsValidOnlyForItsSubjectAndCurrentTokenVersion() {
        String token = service.createToken("person@example.com", 3);

        assertTrue(service.isValid(token, "person@example.com", 3));
        assertFalse(service.isValid(token, "person@example.com", 4));
        assertFalse(service.isValid(token, "another@example.com", 3));
    }

    @Test
    void expiredAndMalformedTokensAreInvalid() throws InterruptedException {
        JwtService shortLivedService = new JwtService("s".repeat(48), 1);
        String expiredToken = shortLivedService.createToken("person@example.com", 3);
        Thread.sleep(20);

        assertFalse(shortLivedService.isValid(expiredToken, "person@example.com", 3));
        assertFalse(service.isValid("not-a-jwt", "person@example.com", 3));
    }

    @Test
    void rejectsNonPositiveTokenExpiration() {
        assertThrows(IllegalArgumentException.class, () -> new JwtService("s".repeat(48), 0));
        assertThrows(IllegalArgumentException.class, () -> new JwtService("s".repeat(48), -1));
    }
}
