package com.smarturl.url;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.smarturl.user.UserEntity;
import com.smarturl.user.UserRepository;
import jakarta.persistence.EntityManager;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.data.domain.PageRequest;

@DataJpaTest(properties = {
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.datasource.url=jdbc:h2:mem:smarturl-test;MODE=MySQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password="
})
class ShortUrlRepositoryTest {
    @Autowired private ShortUrlRepository urlRepository;
    @Autowired private ClickEventRepository clickEventRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private EntityManager entityManager;

    @Test
    void filtersOwnedLinksBySearchStatusAndExpiry() {
        Instant now = Instant.parse("2026-01-01T12:00:00Z");
        UserEntity owner = userRepository.saveAndFlush(
                new UserEntity("Owner", "owner@example.com", "encoded-password"));
        urlRepository.save(new ShortUrl(owner, "https://example.com/active", "active01", null));
        urlRepository.save(new ShortUrl(owner, "https://example.com/expired", "expired1", now.minusSeconds(1)));
        ShortUrl disabled = new ShortUrl(owner, "https://example.com/disabled", "disabled1", null);
        disabled.setActive(false);
        urlRepository.save(disabled);
        entityManager.flush();
        entityManager.clear();

        assertEquals(1, urlRepository.searchOwned(owner.getId(), "active", "active", now, PageRequest.of(0, 10)).getTotalElements());
        assertEquals(1, urlRepository.searchOwned(owner.getId(), "", "expired", now, PageRequest.of(0, 10)).getTotalElements());
        assertEquals(1, urlRepository.searchOwned(owner.getId(), "", "disabled", now, PageRequest.of(0, 10)).getTotalElements());
        assertEquals(0, urlRepository.searchOwned(owner.getId(), "missing", "all", now, PageRequest.of(0, 10)).getTotalElements());
        assertEquals(1, urlRepository.countExpiredByOwnerId(owner.getId(), now));
    }

    @Test
    void atomicallyIncrementsClicksOnlyForUsableLinksAndCanPageHistory() {
        UserEntity owner = userRepository.saveAndFlush(
                new UserEntity("Owner", "owner@example.com", "encoded-password"));
        ShortUrl url = urlRepository.saveAndFlush(
                new ShortUrl(owner, "https://example.com", "usable01", null));
        Instant now = Instant.parse("2026-01-01T12:00:00Z");
        clickEventRepository.save(new ClickEvent(url));
        entityManager.flush();

        assertEquals(1, urlRepository.registerClickIfUsable(url.getId(), now));
        assertEquals(1, clickEventRepository.findAllByUrlIdOrderByClickedAtDesc(url.getId(), PageRequest.of(0, 10)).getTotalElements());
        entityManager.flush();
        entityManager.clear();
        assertEquals(1, urlRepository.findById(url.getId()).orElseThrow().getClickCount());
    }

    @Test
    void includesClicksExactlyAtTheAnalyticsWindowStart() {
        UserEntity owner = userRepository.saveAndFlush(
                new UserEntity("Owner", "owner@example.com", "encoded-password"));
        ShortUrl url = urlRepository.saveAndFlush(
                new ShortUrl(owner, "https://example.com", "boundary1", null));
        ClickEvent event = clickEventRepository.saveAndFlush(new ClickEvent(url));
        Long eventId = event.getId();
        entityManager.clear();
        Instant persistedClickedAt = clickEventRepository.findById(eventId).orElseThrow().getClickedAt();

        assertEquals(1, clickEventRepository.countByUrlOwnerIdAndClickedAtGreaterThanEqual(
                owner.getId(), persistedClickedAt));
        assertEquals(1L, ((Number) clickEventRepository.dailyClicksByOwner(
                owner.getId(), persistedClickedAt).get(0)[1]).longValue());
    }

    @Test
    void countsUsableAndExpiredLinksForOnlyTheirOwner() {
        Instant now = Instant.parse("2026-01-01T12:00:00Z");
        UserEntity owner = userRepository.saveAndFlush(
                new UserEntity("Owner", "owner@example.com", "encoded-password"));
        UserEntity other = userRepository.saveAndFlush(
                new UserEntity("Other", "other@example.com", "encoded-password"));
        urlRepository.save(new ShortUrl(owner, "https://example.com/no-expiry", "noexpiry", null));
        urlRepository.save(new ShortUrl(owner, "https://example.com/future", "future01", now.plusSeconds(1)));
        urlRepository.save(new ShortUrl(owner, "https://example.com/expired", "expired1", now.minusSeconds(1)));
        ShortUrl disabled = new ShortUrl(owner, "https://example.com/disabled", "disabled1", now.minusSeconds(1));
        disabled.setActive(false);
        urlRepository.save(disabled);
        urlRepository.save(new ShortUrl(other, "https://example.com/other", "other001", null));

        assertEquals(2, urlRepository.countUsableByOwnerId(owner.getId(), now));
        assertEquals(1, urlRepository.countExpiredByOwnerId(owner.getId(), now));
    }
}
