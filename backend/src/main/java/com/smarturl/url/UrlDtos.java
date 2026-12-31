package com.smarturl.url;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;

public final class UrlDtos {
    private UrlDtos() {}

    public record CreateUrlRequest(
            @NotBlank @Size(max = 2048) String originalUrl,
            @Pattern(regexp = "^[A-Za-z0-9_-]{4,40}$", message = "Alias must be 4-40 letters, numbers, underscores, or hyphens.")
                    String customAlias,
            Instant expiresAt) {}

    public record UpdateAliasRequest(
            @NotBlank @Pattern(regexp = "^[A-Za-z0-9_-]{4,40}$", message = "Alias must be 4-40 letters, numbers, underscores, or hyphens.")
                    String customAlias) {}

    public record ActiveUpdateRequest(@NotNull Boolean active) {}

    public record DailyClick(String day, long clicks) {}

    public record ClickHistoryItem(Instant clickedAt) {}

    public record UrlResponse(
            Long id,
            String originalUrl,
            String shortCode,
            String shortUrl,
            long clickCount,
            boolean active,
            Instant createdAt,
            Instant expiresAt,
            List<DailyClick> dailyClicks) {}

    public record AnalyticsSummary(
            long totalUrls,
            long activeUrls,
            long expiredUrls,
            long totalClicks,
            long weekClicks,
            long monthClicks,
            Double weekChangePercent,
            Double monthChangePercent,
            long topLinkClicks,
            List<DailyClick> dailyClicks,
            List<UrlResponse> topLinks) {}
}
