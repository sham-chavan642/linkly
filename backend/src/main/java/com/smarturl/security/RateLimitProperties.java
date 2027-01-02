package com.smarturl.security;

import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "app.rate-limit")
public class RateLimitProperties {
    @Valid
    private final Limit auth = new Limit(10, Duration.ofMinutes(1));

    @Valid
    private final Limit urlWrite = new Limit(20, Duration.ofMinutes(1));

    @Valid
    private final Limit sensitiveWrite = new Limit(30, Duration.ofMinutes(1));

    public Limit getAuth() {
        return auth;
    }

    public Limit getUrlWrite() {
        return urlWrite;
    }

    public Limit getSensitiveWrite() {
        return sensitiveWrite;
    }

    public static class Limit {
        @Min(1)
        private int maxRequests;

        @NotNull
        private Duration window;

        public Limit(int maxRequests, Duration window) {
            this.maxRequests = maxRequests;
            this.window = window;
        }

        public int getMaxRequests() {
            return maxRequests;
        }

        public void setMaxRequests(int maxRequests) {
            this.maxRequests = maxRequests;
        }

        public Duration getWindow() {
            return window;
        }

        public void setWindow(Duration window) {
            this.window = window;
        }

        @AssertTrue
        public boolean isWindowPositive() {
            return window != null && !window.isZero() && !window.isNegative();
        }
    }
}
