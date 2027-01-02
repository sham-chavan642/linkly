package com.smarturl.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

class ApiRateLimitFilterTest {
    @AfterEach
    void clearAuthentication() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void limitsUrlWritesPerUserAndReturnsAConsistentTooManyRequestsResponse() throws Exception {
        RateLimitProperties properties = new RateLimitProperties();
        properties.getUrlWrite().setMaxRequests(1);
        properties.getUrlWrite().setWindow(Duration.ofMinutes(1));
        ApiRateLimitFilter filter = new ApiRateLimitFilter(properties);
        AtomicInteger passedThrough = new AtomicInteger();
        setAuthentication("user@example.com");

        MockHttpServletResponse accepted = new MockHttpServletResponse();
        filter.doFilter(urlWriteRequest(), accepted,
                (request, response) -> passedThrough.incrementAndGet());

        MockHttpServletResponse limited = new MockHttpServletResponse();
        filter.doFilter(urlWriteRequest(), limited,
                (request, response) -> passedThrough.incrementAndGet());

        assertEquals(1, passedThrough.get());
        assertEquals(429, limited.getStatus());
        assertTrue(limited.getContentType().startsWith("application/json"));
        assertTrue(Long.parseLong(limited.getHeader("Retry-After")) > 0);
        assertEquals("{\"message\":\"Too many requests. Please try again later.\"}",
                limited.getContentAsString());
    }

    @Test
    void appliesUrlWriteLimitsIndependentlyToEachAuthenticatedUser() throws Exception {
        RateLimitProperties properties = new RateLimitProperties();
        properties.getUrlWrite().setMaxRequests(1);
        ApiRateLimitFilter filter = new ApiRateLimitFilter(properties);

        setAuthentication("first@example.com");
        MockHttpServletResponse firstResponse = new MockHttpServletResponse();
        filter.doFilter(urlWriteRequest(), firstResponse, (request, response) -> {});

        setAuthentication("second@example.com");
        MockHttpServletResponse secondResponse = new MockHttpServletResponse();
        filter.doFilter(urlWriteRequest(), secondResponse, (request, response) -> {});

        assertEquals(200, firstResponse.getStatus());
        assertEquals(200, secondResponse.getStatus());
    }

    private MockHttpServletRequest urlWriteRequest() {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/urls");
        request.setRemoteAddr("192.0.2.10");
        return request;
    }

    private void setAuthentication(String username) {
        var authentication = new UsernamePasswordAuthenticationToken(
                username, null, List.of(new SimpleGrantedAuthority("ROLE_USER")));
        SecurityContextHolder.getContext().setAuthentication(authentication);
    }
}
