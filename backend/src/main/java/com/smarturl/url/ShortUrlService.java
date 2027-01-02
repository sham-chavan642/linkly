package com.smarturl.url;

import com.smarturl.url.UrlDtos.AnalyticsSummary;
import com.smarturl.url.UrlDtos.ClickHistoryItem;
import com.smarturl.url.UrlDtos.CreateUrlRequest;
import com.smarturl.url.UrlDtos.DailyClick;
import com.smarturl.url.UrlDtos.UrlResponse;
import com.smarturl.user.UserEntity;
import com.smarturl.user.UserRepository;
import jakarta.persistence.EntityNotFoundException;
import java.net.URI;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ShortUrlService {
    private static final int CODE_ATTEMPTS = 5;
    private final ShortUrlRepository urlRepository;
    private final ClickEventRepository clickEventRepository;
    private final UserRepository userRepository;
    private final ShortCodeGenerator codeGenerator;
    private final ClickEventPublisher clickEventPublisher;
    private final String publicBaseUrl;

    public ShortUrlService(
            ShortUrlRepository urlRepository,
            ClickEventRepository clickEventRepository,
            UserRepository userRepository,
            ShortCodeGenerator codeGenerator,
            ClickEventPublisher clickEventPublisher,
            @Value("${app.public-base-url}") String publicBaseUrl) {
        this.urlRepository = urlRepository;
        this.clickEventRepository = clickEventRepository;
        this.userRepository = userRepository;
        this.codeGenerator = codeGenerator;
        this.clickEventPublisher = clickEventPublisher;
        this.publicBaseUrl = publicBaseUrl.replaceAll("/+$", "");
    }

    @Transactional
    public UrlResponse create(Long ownerId, CreateUrlRequest request) {
        String destination = validateUrl(request.originalUrl());
        if (request.expiresAt() != null && !request.expiresAt().isAfter(Instant.now())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Expiration must be in the future.");
        }
        String code = request.customAlias() == null || request.customAlias().isBlank()
                ? generateUniqueCode()
                : validateAlias(request.customAlias().trim());
        if (urlRepository.existsByShortCode(code)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "That short alias is already in use.");
        }
        UserEntity owner = userRepository.findById(ownerId)
                .orElseThrow(() -> new EntityNotFoundException("Account not found."));
        try {
            ShortUrl saved = urlRepository.saveAndFlush(new ShortUrl(owner, destination, code, request.expiresAt()));
            return toResponse(saved, List.of());
        } catch (DataIntegrityViolationException exception) {
            if (request.customAlias() != null && !request.customAlias().isBlank()) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "That short alias is already in use.");
            }
            throw exception;
        }
    }

    @Transactional(readOnly = true)
    public Page<UrlResponse> list(Long ownerId, String query, String status, Pageable pageable) {
        String normalizedStatus = status == null ? "all" : status.trim().toLowerCase(Locale.ROOT);
        if (!List.of("all", "active", "expired", "disabled").contains(normalizedStatus)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose a valid link status filter.");
        }
        String normalizedQuery = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        if (pageable.getPageNumber() > 10_000) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Page number is out of range.");
        }
        Pageable safePage = PageRequest.of(Math.max(0, pageable.getPageNumber()),
                Math.max(1, Math.min(pageable.getPageSize(), 50)));
        return urlRepository.searchOwned(ownerId, normalizedQuery, normalizedStatus, Instant.now(), safePage)
                .map(url -> toResponse(url, List.of()));
    }

    @Transactional(readOnly = true)
    public UrlResponse get(Long ownerId, Long id) {
        ShortUrl url = ownedUrl(ownerId, id);
        return toResponse(url, dailyClicks(clickEventRepository.dailyClicksByUrl(url.getId(), Instant.now().minus(30, ChronoUnit.DAYS))));
    }

    @Transactional(readOnly = true)
    public Page<ClickHistoryItem> clickHistory(Long ownerId, Long id, Pageable pageable) {
        ShortUrl url = ownedUrl(ownerId, id);
        if (pageable.getPageNumber() > 10_000) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Page number is out of range.");
        }
        Pageable safePage = PageRequest.of(Math.max(0, pageable.getPageNumber()),
                Math.max(1, Math.min(pageable.getPageSize(), 100)));
        return clickEventRepository.findAllByUrlIdOrderByClickedAtDesc(url.getId(), safePage)
                .map(event -> new ClickHistoryItem(event.getClickedAt()));
    }

    @Transactional
    public UrlResponse updateAlias(Long ownerId, Long id, String alias) {
        ShortUrl url = ownedUrl(ownerId, id);
        if (!url.getShortCode().equals(alias) && urlRepository.existsByShortCode(alias)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "That short alias is already in use.");
        }
        url.setShortCode(validateAlias(alias));
        try {
            return toResponse(urlRepository.saveAndFlush(url), List.of());
        } catch (DataIntegrityViolationException exception) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "That short alias is already in use.");
        }
    }

    @Transactional
    public UrlResponse setActive(Long ownerId, Long id, boolean active) {
        ShortUrl url = ownedUrl(ownerId, id);
        url.setActive(active);
        return toResponse(urlRepository.save(url), List.of());
    }

    @Transactional
    public void delete(Long ownerId, Long id) {
        ShortUrl url = ownedUrl(ownerId, id);
        urlRepository.delete(url);
    }

    @Transactional
    public String recordClick(String shortCode) {
        ShortUrl url = urlRepository.findByShortCode(shortCode)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "This short link does not exist."));
        if (!url.isActive()) {
            throw new ResponseStatusException(HttpStatus.GONE, "This short link has been disabled.");
        }
        if (url.getExpiresAt() != null && !url.getExpiresAt().isAfter(Instant.now())) {
            throw new ResponseStatusException(HttpStatus.GONE, "This short link has expired.");
        }
        String destination = validateRedirectDestination(url.getOriginalUrl());
        Instant clickedAt = Instant.now();
        if (urlRepository.registerClickIfUsable(url.getId(), clickedAt) == 0) {
            throw new ResponseStatusException(HttpStatus.GONE, "This short link is no longer available.");
        }
        clickEventPublisher.publish(url, clickedAt);
        return destination;
    }

    @Transactional(readOnly = true)
    public AnalyticsSummary summary(Long ownerId) {
        Instant now = Instant.now();
        List<UrlResponse> topLinks = urlRepository.findTopByOwnerId(ownerId, PageRequest.of(0, 5))
                .stream().map(url -> toResponse(url, List.of())).toList();
        long topClicks = topLinks.isEmpty() ? 0 : topLinks.get(0).clickCount();
        Instant weekStart = now.minus(7, ChronoUnit.DAYS);
        Instant previousWeekStart = now.minus(14, ChronoUnit.DAYS);
        Instant monthStart = now.minus(30, ChronoUnit.DAYS);
        Instant previousMonthStart = now.minus(60, ChronoUnit.DAYS);
        long weekClicks = clickEventRepository.countByUrlOwnerIdAndClickedAtGreaterThanEqual(ownerId, weekStart);
        long previousWeekClicks = clickEventRepository
                .countByUrlOwnerIdAndClickedAtGreaterThanEqualAndClickedAtLessThan(ownerId, previousWeekStart, weekStart);
        long monthClicks = clickEventRepository.countByUrlOwnerIdAndClickedAtGreaterThanEqual(ownerId, monthStart);
        long previousMonthClicks = clickEventRepository
                .countByUrlOwnerIdAndClickedAtGreaterThanEqualAndClickedAtLessThan(ownerId, previousMonthStart, monthStart);
        return new AnalyticsSummary(
                urlRepository.countByOwnerId(ownerId),
                urlRepository.countUsableByOwnerId(ownerId, now),
                urlRepository.countExpiredByOwnerId(ownerId, now),
                urlRepository.sumClicksByOwnerId(ownerId),
                weekClicks,
                monthClicks,
                changePercent(weekClicks, previousWeekClicks),
                changePercent(monthClicks, previousMonthClicks),
                topClicks,
                dailyClicks(clickEventRepository.dailyClicksByOwner(ownerId, now.minus(30, ChronoUnit.DAYS))),
                topLinks);
    }

    public String getPublicUrl(String shortCode) {
        return publicBaseUrl + "/" + shortCode;
    }

    @Transactional(readOnly = true)
    public Long getOwnerId(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new EntityNotFoundException("Account not found."))
                .getId();
    }

    private ShortUrl ownedUrl(Long ownerId, Long id) {
        return urlRepository.findByIdAndOwnerId(id, ownerId)
                .orElseThrow(() -> new EntityNotFoundException("Link not found."));
    }

    private UrlResponse toResponse(ShortUrl url, List<DailyClick> dailyClicks) {
        return new UrlResponse(url.getId(), url.getOriginalUrl(), url.getShortCode(),
                getPublicUrl(url.getShortCode()), url.getClickCount(), url.isActive(),
                url.getCreatedAt(), url.getExpiresAt(), dailyClicks);
    }

    private List<DailyClick> dailyClicks(List<Object[]> rows) {
        return rows.stream().map(row -> new DailyClick(row[0].toString(), ((Number) row[1]).longValue())).toList();
    }

    private Double changePercent(long current, long previous) {
        if (previous == 0) return null;
        return ((double) (current - previous) / previous) * 100.0;
    }

    private String generateUniqueCode() {
        for (int attempt = 0; attempt < CODE_ATTEMPTS; attempt++) {
            String code = codeGenerator.generate();
            if (!urlRepository.existsByShortCode(code)) return code;
        }
        throw new IllegalStateException("Could not allocate a unique short code. Please retry.");
    }

    private String validateAlias(String alias) {
        if (List.of("login", "register").contains(alias.toLowerCase(Locale.ROOT))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "That alias is reserved by SmartURL.");
        }
        return alias;
    }

    private String validateUrl(String value) {
        try {
            if (value == null) {
                throw new IllegalArgumentException();
            }
            URI uri = URI.create(value.trim());
            String scheme = uri.getScheme();
            if (scheme == null || !(scheme.toLowerCase(Locale.ROOT).equals("http")
                    || scheme.toLowerCase(Locale.ROOT).equals("https"))
                    || uri.getHost() == null || uri.getUserInfo() != null
                    || uri.getPort() > 65_535 || uri.getRawAuthority().endsWith(":")) {
                throw new IllegalArgumentException();
            }
            return uri.toASCIIString();
        } catch (IllegalArgumentException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Enter a valid http or https URL.");
        }
    }

    private String validateRedirectDestination(String value) {
        try {
            return validateUrl(value);
        } catch (ResponseStatusException exception) {
            throw new ResponseStatusException(HttpStatus.GONE, "This short link is no longer available.");
        }
    }
}
