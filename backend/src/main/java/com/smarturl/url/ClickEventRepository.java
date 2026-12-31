package com.smarturl.url;

import java.time.Instant;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ClickEventRepository extends JpaRepository<ClickEvent, Long> {
    long countByUrlOwnerIdAndClickedAtGreaterThanEqual(Long ownerId, Instant from);
    long countByUrlOwnerIdAndClickedAtGreaterThanEqualAndClickedAtLessThan(
            Long ownerId, Instant from, Instant to);
    boolean existsByEventId(String eventId);
    Page<ClickEvent> findAllByUrlIdOrderByClickedAtDesc(Long urlId, Pageable pageable);

    @Query(value = """
            SELECT CAST(c.clicked_at AS DATE) AS click_date, COUNT(*) AS clicks
            FROM click_events c
            JOIN short_urls u ON u.id = c.url_id
            WHERE u.owner_id = :ownerId AND c.clicked_at >= :from
            GROUP BY CAST(c.clicked_at AS DATE)
            ORDER BY CAST(c.clicked_at AS DATE)
            """, nativeQuery = true)
    List<Object[]> dailyClicksByOwner(@Param("ownerId") Long ownerId, @Param("from") Instant from);

    @Query(value = """
            SELECT CAST(c.clicked_at AS DATE) AS click_date, COUNT(*) AS clicks
            FROM click_events c
            WHERE c.url_id = :urlId AND c.clicked_at >= :from
            GROUP BY CAST(c.clicked_at AS DATE)
            ORDER BY CAST(c.clicked_at AS DATE)
            """, nativeQuery = true)
    List<Object[]> dailyClicksByUrl(@Param("urlId") Long urlId, @Param("from") Instant from);
}
