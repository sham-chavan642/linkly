package com.smarturl.url;

import java.time.Instant;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "app.kafka.enabled", havingValue = "true")
public class KafkaClickEventPublisher implements ClickEventPublisher {
    private static final Logger log = LoggerFactory.getLogger(KafkaClickEventPublisher.class);
    private final KafkaTemplate<String, ClickEventPayload> kafkaTemplate;
    private final String topic;

    public KafkaClickEventPublisher(
            KafkaTemplate<String, ClickEventPayload> kafkaTemplate,
            @org.springframework.beans.factory.annotation.Value("${app.kafka.topic:smarturl.click-events}") String topic) {
        this.kafkaTemplate = kafkaTemplate;
        this.topic = topic;
    }

    @Override
    public void publish(ShortUrl url, Instant clickedAt) {
        ClickEventPayload payload = new ClickEventPayload(
                UUID.randomUUID().toString(), url.getId(), url.getShortCode(), clickedAt);
        kafkaTemplate.send(topic, payload.urlId().toString(), payload)
                .whenComplete((result, error) -> {
                    if (error != null) {
                        log.error("Could not publish click event {} for URL {}", payload.eventId(), payload.urlId(), error);
                    }
                });
    }
}
