package com.smarturl.url;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@ConditionalOnProperty(name = "app.kafka.enabled", havingValue = "true")
public class KafkaClickEventConsumer {
    private static final Logger log = LoggerFactory.getLogger(KafkaClickEventConsumer.class);
    private final ClickEventRepository clickEventRepository;
    private final ShortUrlRepository shortUrlRepository;

    public KafkaClickEventConsumer(
            ClickEventRepository clickEventRepository,
            ShortUrlRepository shortUrlRepository) {
        this.clickEventRepository = clickEventRepository;
        this.shortUrlRepository = shortUrlRepository;
    }

    @KafkaListener(
            topics = "${app.kafka.topic:smarturl.click-events}",
            groupId = "${spring.kafka.consumer.group-id:smarturl-api}")
    @Transactional
    public void consume(ClickEventPayload payload) {
        try {
            if (payload == null) {
                log.warn("Discarding click event with a null payload");
                return;
            }
            if (clickEventRepository.existsByEventId(payload.eventId())) return;
            ShortUrl url = shortUrlRepository.findById(payload.urlId()).orElse(null);
            if (url == null) {
                log.warn("Discarding click event {} for missing URL {}", payload.eventId(), payload.urlId());
                return;
            }
            if (!url.getShortCode().equals(payload.shortCode())) {
                log.warn("Discarding click event {} because short code does not match URL {}", payload.eventId(), payload.urlId());
                return;
            }
            clickEventRepository.save(new ClickEvent(url, payload));
        } catch (IllegalArgumentException exception) {
            log.warn("Discarding invalid click event payload: {}", exception.getMessage());
        }
    }
}
