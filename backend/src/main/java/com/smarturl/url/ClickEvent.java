package com.smarturl.url;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "click_events", indexes = {
        @Index(name = "idx_click_events_url_time", columnList = "url_id,clicked_at"),
        @Index(name = "idx_click_events_time", columnList = "clicked_at"),
        @Index(name = "uk_click_events_event_id", columnList = "event_id", unique = true)
})
public class ClickEvent {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "url_id", nullable = false)
    private ShortUrl url;

    @Column(name = "clicked_at", nullable = false, updatable = false)
    private Instant clickedAt;

    @Column(name = "event_id", nullable = false, unique = true, length = 36)
    private String eventId;

    protected ClickEvent() {
    }

    public ClickEvent(ShortUrl url) {
        this.url = url;
        this.eventId = java.util.UUID.randomUUID().toString();
    }

    public ClickEvent(ShortUrl url, ClickEventPayload payload) {
        this.url = url;
        this.eventId = payload.eventId();
        this.clickedAt = payload.clickedAt();
    }

    @PrePersist
    void setClickedAt() {
        if (clickedAt == null) clickedAt = Instant.now();
        if (eventId == null) eventId = java.util.UUID.randomUUID().toString();
    }

    public Long getId() { return id; }
    public Instant getClickedAt() { return clickedAt; }
    public String getEventId() { return eventId; }
}
