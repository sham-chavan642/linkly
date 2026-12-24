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
        @Index(name = "idx_click_events_time", columnList = "clicked_at")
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

    protected ClickEvent() {
    }

    public ClickEvent(ShortUrl url) {
        this.url = url;
    }

    @PrePersist
    void setClickedAt() {
        clickedAt = Instant.now();
    }

    public Long getId() { return id; }
    public Instant getClickedAt() { return clickedAt; }
}
