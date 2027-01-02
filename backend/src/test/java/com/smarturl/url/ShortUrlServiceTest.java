package com.smarturl.url;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.smarturl.user.UserRepository;
import com.smarturl.url.UrlDtos.CreateUrlRequest;
import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

@ExtendWith(MockitoExtension.class)
class ShortUrlServiceTest {
    @Mock private ShortUrlRepository urlRepository;
    @Mock private ClickEventRepository clickEventRepository;
    @Mock private UserRepository userRepository;
    @Mock private ClickEventPublisher clickEventPublisher;

    private ShortUrlService service;

    @BeforeEach
    void setUp() {
        service = new ShortUrlService(urlRepository, clickEventRepository, userRepository,
                new ShortCodeGenerator(), clickEventPublisher, "https://short.example");
    }

    @Test
    void rejectsNonHttpDestinationBeforeDatabaseAccess() {
        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> service.create(1L, new CreateUrlRequest("javascript:alert(1)", null, null)));

        assertEquals(HttpStatus.BAD_REQUEST, error.getStatusCode());
        verifyNoInteractions(urlRepository, userRepository);
    }

    @Test
    void rejectsMalformedAndOutOfRangeDestinationPortsBeforeDatabaseAccess() {
        for (String url : java.util.List.of("https://example.com:", "https://example.com:65536")) {
            ResponseStatusException error = assertThrows(ResponseStatusException.class,
                    () -> service.create(1L, new CreateUrlRequest(url, null, null)));

            assertEquals(HttpStatus.BAD_REQUEST, error.getStatusCode());
        }
        verifyNoInteractions(urlRepository, userRepository);
    }

    @Test
    void rejectsExpirationThatIsNotInTheFuture() {
        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> service.create(1L,
                        new CreateUrlRequest("https://example.com", null, Instant.now().minusSeconds(1))));

        assertEquals(HttpStatus.BAD_REQUEST, error.getStatusCode());
        verifyNoInteractions(urlRepository, userRepository);
    }

    @Test
    void rejectsAliasesThatWouldShadowAuthenticationPages() {
        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> service.create(1L,
                        new CreateUrlRequest("https://example.com", "login", null)));

        assertEquals(HttpStatus.BAD_REQUEST, error.getStatusCode());
        verifyNoInteractions(urlRepository, userRepository);
    }

    @Test
    void rejectsDuplicateCustomAliasesBeforeCreatingALink() {
        when(urlRepository.existsByShortCode("my-alias")).thenReturn(true);

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> service.create(1L,
                        new CreateUrlRequest("https://example.com", "my-alias", null)));

        assertEquals(HttpStatus.CONFLICT, error.getStatusCode());
        verifyNoInteractions(userRepository);
    }

    @Test
    void recordsOnlyClicksThatPassTheAtomicActiveAndExpiryCheck() {
        ShortUrl url = mock(ShortUrl.class);
        when(urlRepository.findByShortCode("code1234")).thenReturn(Optional.of(url));
        when(url.isActive()).thenReturn(true);
        when(url.getExpiresAt()).thenReturn(null);
        when(url.getId()).thenReturn(12L);
        when(url.getOriginalUrl()).thenReturn("https://example.com");
        when(urlRepository.registerClickIfUsable(eq(12L), any(Instant.class))).thenReturn(1);

        String destination = service.recordClick("code1234");

        assertEquals("https://example.com", destination);
        verify(clickEventPublisher).publish(eq(url), any(Instant.class));
        verify(urlRepository, never()).save(any(ShortUrl.class));
    }

    @Test
    void missingShortCodeDoesNotRecordAClick() {
        when(urlRepository.findByShortCode("missing1")).thenReturn(Optional.empty());

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> service.recordClick("missing1"));

        assertEquals(HttpStatus.NOT_FOUND, error.getStatusCode());
        verifyNoInteractions(clickEventRepository);
        verifyNoInteractions(clickEventPublisher);
        verify(urlRepository, never()).registerClickIfUsable(any(), any());
    }

    @Test
    void disabledLinkDoesNotRecordAClick() {
        ShortUrl url = mock(ShortUrl.class);
        when(urlRepository.findByShortCode("code1234")).thenReturn(Optional.of(url));
        when(url.isActive()).thenReturn(false);

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> service.recordClick("code1234"));

        assertEquals(HttpStatus.GONE, error.getStatusCode());
        verify(urlRepository, never()).registerClickIfUsable(any(), any());
        verifyNoInteractions(clickEventRepository);
    }

    @Test
    void expiredLinkDoesNotRecordAClick() {
        ShortUrl url = mock(ShortUrl.class);
        when(urlRepository.findByShortCode("code1234")).thenReturn(Optional.of(url));
        when(url.isActive()).thenReturn(true);
        when(url.getExpiresAt()).thenReturn(Instant.now().minusSeconds(1));

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> service.recordClick("code1234"));

        assertEquals(HttpStatus.GONE, error.getStatusCode());
        verify(urlRepository, never()).registerClickIfUsable(any(), any());
        verifyNoInteractions(clickEventRepository);
    }

    @Test
    void refusesUnsafeStoredDestinationWithoutRegisteringAClick() {
        ShortUrl url = mock(ShortUrl.class);
        when(urlRepository.findByShortCode("code1234")).thenReturn(Optional.of(url));
        when(url.isActive()).thenReturn(true);
        when(url.getExpiresAt()).thenReturn(null);
        when(url.getOriginalUrl()).thenReturn("javascript:alert(1)");

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> service.recordClick("code1234"));

        assertEquals(HttpStatus.GONE, error.getStatusCode());
        verify(urlRepository, never()).registerClickIfUsable(any(), any());
        verifyNoInteractions(clickEventPublisher, clickEventRepository);
    }

    @Test
    void doesNotRecordEventWhenLinkBecomesUnavailableDuringClick() {
        ShortUrl url = mock(ShortUrl.class);
        when(urlRepository.findByShortCode("code1234")).thenReturn(Optional.of(url));
        when(url.isActive()).thenReturn(true);
        when(url.getExpiresAt()).thenReturn(null);
        when(url.getId()).thenReturn(12L);
        when(url.getOriginalUrl()).thenReturn("https://example.com");
        when(urlRepository.registerClickIfUsable(eq(12L), any(Instant.class))).thenReturn(0);

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> service.recordClick("code1234"));

        assertEquals(HttpStatus.GONE, error.getStatusCode());
        verify(clickEventRepository, never()).save(any(ClickEvent.class));
    }

    @Test
    void calculatesPeriodClicksAndComparisonsFromRealEvents() {
        when(urlRepository.findTopByOwnerId(eq(1L), any())).thenReturn(java.util.List.of());
        when(urlRepository.countByOwnerId(1L)).thenReturn(3L);
        when(urlRepository.countUsableByOwnerId(eq(1L), any(Instant.class))).thenReturn(2L);
        when(urlRepository.countExpiredByOwnerId(eq(1L), any(Instant.class))).thenReturn(1L);
        when(urlRepository.sumClicksByOwnerId(1L)).thenReturn(18L);
        when(clickEventRepository.countByUrlOwnerIdAndClickedAtGreaterThanEqual(eq(1L), any(Instant.class)))
                .thenReturn(12L, 18L);
        when(clickEventRepository.countByUrlOwnerIdAndClickedAtGreaterThanEqualAndClickedAtLessThan(
                eq(1L), any(Instant.class), any(Instant.class))).thenReturn(8L, 12L);
        when(clickEventRepository.dailyClicksByOwner(eq(1L), any(Instant.class))).thenReturn(java.util.List.of());

        UrlDtos.AnalyticsSummary summary = service.summary(1L);

        assertEquals(18L, summary.totalClicks());
        assertEquals(12L, summary.weekClicks());
        assertEquals(18L, summary.monthClicks());
        assertEquals(50.0, summary.weekChangePercent());
        assertEquals(50.0, summary.monthChangePercent());
    }
}
