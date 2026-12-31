package com.smarturl.url;

import java.time.Instant;
import java.util.UUID;

public record ClickEventPayload(String eventId, Long urlId, String shortCode, Instant clickedAt) {
    public ClickEventPayload {
        if (eventId == null || eventId.isBlank()) {
            throw new IllegalArgumentException("eventId is required");
        }
        try {
            UUID.fromString(eventId);
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException("eventId must be a UUID");
        }
        if (urlId == null || urlId <= 0) {
            throw new IllegalArgumentException("urlId is required");
        }
        if (shortCode == null || !shortCode.matches("[A-Za-z0-9_-]{4,40}")) {
            throw new IllegalArgumentException("shortCode is invalid");
        }
        if (clickedAt == null) {
            throw new IllegalArgumentException("clickedAt is required");
        }
    }
}
