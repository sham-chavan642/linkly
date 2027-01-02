package com.smarturl.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
public class ApiRateLimitFilter extends OncePerRequestFilter {
    private static final String RATE_LIMIT_RESPONSE =
            "{\"message\":\"Too many requests. Please try again later.\"}";
    private static final int CLEANUP_INTERVAL = 256;

    private final RateLimitProperties limits;
    private final ConcurrentHashMap<BucketKey, Bucket> buckets = new ConcurrentHashMap<>();
    private final AtomicInteger requestsSinceCleanup = new AtomicInteger();

    public ApiRateLimitFilter(RateLimitProperties limits) {
        this.limits = limits;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        RateLimit rateLimit = rateLimitFor(request);
        if (rateLimit == null) {
            filterChain.doFilter(request, response);
            return;
        }

        long now = System.nanoTime();
        BucketKey key = new BucketKey(rateLimit.name(), rateLimit.subject(request));
        AtomicLong retryAfterSeconds = new AtomicLong();
        buckets.compute(key, (ignored, current) -> {
            long windowNanos = rateLimit.limit().getWindow().toNanos();
            if (current == null || now - current.windowStartedAtNanos() >= windowNanos) {
                current = new Bucket(now, 0);
            }
            if (current.requests() >= rateLimit.limit().getMaxRequests()) {
                long remainingNanos = windowNanos - (now - current.windowStartedAtNanos());
                long seconds = remainingNanos / 1_000_000_000L;
                if (remainingNanos % 1_000_000_000L != 0) {
                    seconds++;
                }
                retryAfterSeconds.set(Math.max(1, seconds));
                return current;
            }
            return new Bucket(current.windowStartedAtNanos(), current.requests() + 1);
        });

        if (retryAfterSeconds.get() > 0) {
            response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
            response.setHeader("Retry-After", Long.toString(retryAfterSeconds.get()));
            response.setContentType("application/json");
            response.setCharacterEncoding("UTF-8");
            response.getWriter().write(RATE_LIMIT_RESPONSE);
            return;
        }

        cleanupExpiredBuckets(now);
        filterChain.doFilter(request, response);
    }

    private RateLimit rateLimitFor(HttpServletRequest request) {
        String path = request.getRequestURI().substring(request.getContextPath().length());
        String method = request.getMethod();
        if ("POST".equals(method) && ("/api/auth/login".equals(path) || "/api/auth/register".equals(path))) {
            return new RateLimit("auth", limits.getAuth());
        }
        if (!path.startsWith("/api/") || !isWriteMethod(method)) {
            return null;
        }

        if ("/api/urls".equals(path) || path.startsWith("/api/urls/")) {
            return new RateLimit("url-write", limits.getUrlWrite());
        }
        return new RateLimit("sensitive-write", limits.getSensitiveWrite());
    }

    private boolean isWriteMethod(String method) {
        return "POST".equals(method) || "PUT".equals(method)
                || "PATCH".equals(method) || "DELETE".equals(method);
    }

    private void cleanupExpiredBuckets(long now) {
        if (requestsSinceCleanup.incrementAndGet() % CLEANUP_INTERVAL != 0) {
            return;
        }
        buckets.entrySet().removeIf(entry -> {
            long windowNanos = limitFor(entry.getKey().rate()).getWindow().toNanos();
            return now - entry.getValue().windowStartedAtNanos() >= windowNanos;
        });
    }

    private RateLimitProperties.Limit limitFor(String rate) {
        return switch (rate) {
            case "auth" -> limits.getAuth();
            case "url-write" -> limits.getUrlWrite();
            default -> limits.getSensitiveWrite();
        };
    }

    private record RateLimit(String name, RateLimitProperties.Limit limit) {
        private String subject(HttpServletRequest request) {
            if ("auth".equals(name)) {
                return "client:" + request.getRemoteAddr();
            }
            Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
            return authentication == null || !authentication.isAuthenticated()
                    ? "client:" + request.getRemoteAddr()
                    : "user:" + authentication.getName();
        }
    }

    private record BucketKey(String rate, String subject) {}

    private record Bucket(long windowStartedAtNanos, int requests) {}
}
