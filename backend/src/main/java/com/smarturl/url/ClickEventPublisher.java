package com.smarturl.url;

import java.time.Instant;

public interface ClickEventPublisher {
    void publish(ShortUrl url, Instant clickedAt);
}
