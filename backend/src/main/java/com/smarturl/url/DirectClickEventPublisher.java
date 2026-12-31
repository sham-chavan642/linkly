package com.smarturl.url;

import java.time.Instant;
import java.util.UUID;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "app.kafka.enabled", havingValue = "false", matchIfMissing = true)
public class DirectClickEventPublisher implements ClickEventPublisher {
    private final ClickEventRepository clickEventRepository;

    public DirectClickEventPublisher(ClickEventRepository clickEventRepository) {
        this.clickEventRepository = clickEventRepository;
    }

    @Override
    public void publish(ShortUrl url, Instant clickedAt) {
        clickEventRepository.save(new ClickEvent(url,
                new ClickEventPayload(UUID.randomUUID().toString(), url.getId(), url.getShortCode(), clickedAt)));
    }
}
