package com.smarturl.url;

import java.time.Instant;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ClickEventRepository extends JpaRepository<ClickEvent, Long> {
    long countByUrlOwnerIdAndClickedAtAfter(Long ownerId, Instant after);

    @Query(value = """
            SELECT DATE_FORMAT(c.clicked_at, '%Y-%m-%d') AS day, COUNT(*) AS clicks
            FROM click_events c
            JOIN short_urls u ON u.id = c.url_id
            WHERE u.owner_id = :ownerId AND c.clicked_at >= :from
            GROUP BY DATE(c.clicked_at)
            ORDER BY DATE(c.clicked_at)
            """, nativeQuery = true)
    List<Object[]> dailyClicksByOwner(@Param("ownerId") Long ownerId, @Param("from") Instant from);

    @Query(value = """
            SELECT DATE_FORMAT(c.clicked_at, '%Y-%m-%d') AS day, COUNT(*) AS clicks
            FROM click_events c
            WHERE c.url_id = :urlId AND c.clicked_at >= :from
            GROUP BY DATE(c.clicked_at)
            ORDER BY DATE(c.clicked_at)
            """, nativeQuery = true)
    List<Object[]> dailyClicksByUrl(@Param("urlId") Long urlId, @Param("from") Instant from);
}
