package com.smarturl.url;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ClickEventPayloadTest {
    @Test
    void rejectsMissingAndMalformedPayloadFields() {
        assertThrows(IllegalArgumentException.class,
                () -> new ClickEventPayload("", 1L, "valid01", Instant.now()));
        assertThrows(IllegalArgumentException.class,
                () -> new ClickEventPayload(UUID.randomUUID().toString(), 0L, "valid01", Instant.now()));
        assertThrows(IllegalArgumentException.class,
                () -> new ClickEventPayload(UUID.randomUUID().toString(), 1L, "bad alias", Instant.now()));
        assertThrows(IllegalArgumentException.class,
                () -> new ClickEventPayload(UUID.randomUUID().toString(), 1L, "valid01", null));
    }

    @Test
    void acceptsACompleteValidatedPayload() {
        ClickEventPayload payload = new ClickEventPayload(
                UUID.randomUUID().toString(), 1L, "valid01", Instant.parse("2026-01-01T12:00:00Z"));

        assertTrue(payload.eventId().matches("[0-9a-f-]{36}"));
    }
}
