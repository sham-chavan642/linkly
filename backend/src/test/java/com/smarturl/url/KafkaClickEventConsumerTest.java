package com.smarturl.url;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class KafkaClickEventConsumerTest {
    @Test
    void ignoresDuplicateEventIds() {
        ClickEventRepository clickEvents = mock(ClickEventRepository.class);
        ShortUrlRepository urls = mock(ShortUrlRepository.class);
        KafkaClickEventConsumer consumer = new KafkaClickEventConsumer(clickEvents, urls);
        String eventId = UUID.randomUUID().toString();
        when(clickEvents.existsByEventId(eventId)).thenReturn(true);

        consumer.consume(new ClickEventPayload(eventId, 12L, "valid01", Instant.now()));

        verify(clickEvents).existsByEventId(eventId);
        verifyNoInteractions(urls);
        verify(clickEvents, never()).save(org.mockito.ArgumentMatchers.any(ClickEvent.class));
    }

    @Test
    void rejectsPayloadWhoseShortCodeDoesNotMatchTheUrl() {
        ClickEventRepository clickEvents = mock(ClickEventRepository.class);
        ShortUrlRepository urls = mock(ShortUrlRepository.class);
        KafkaClickEventConsumer consumer = new KafkaClickEventConsumer(clickEvents, urls);
        ShortUrl url = mock(ShortUrl.class);
        when(urls.findById(12L)).thenReturn(Optional.of(url));
        when(url.getShortCode()).thenReturn("valid01");

        consumer.consume(new ClickEventPayload(
                UUID.randomUUID().toString(), 12L, "changed1", Instant.now()));

        verify(clickEvents, never()).save(org.mockito.ArgumentMatchers.any(ClickEvent.class));
    }
}
