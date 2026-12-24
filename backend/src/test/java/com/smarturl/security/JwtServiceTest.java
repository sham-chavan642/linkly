package com.smarturl.security;

import static org.junit.jupiter.api.Assertions.assertFalse;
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
}
