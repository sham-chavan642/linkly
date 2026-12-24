package com.smarturl.url;

import java.util.List;
import java.util.Optional;
import java.time.Instant;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ShortUrlRepository extends JpaRepository<ShortUrl, Long> {
    boolean existsByShortCode(String shortCode);
    Optional<ShortUrl> findByShortCode(String shortCode);
    Optional<ShortUrl> findByIdAndOwnerId(Long id, Long ownerId);
    long countByOwnerId(Long ownerId);

    @Query("select count(u) from ShortUrl u where u.owner.id = :ownerId and u.active = true and u.expiresAt is not null and u.expiresAt <= :time")
    long countExpiredByOwnerId(@Param("ownerId") Long ownerId, @Param("time") Instant time);

    @Modifying
    @Query("""
            update ShortUrl u
            set u.clickCount = u.clickCount + 1, u.updatedAt = :now
            where u.id = :id and u.active = true and (u.expiresAt is null or u.expiresAt > :now)
            """)
    int registerClickIfUsable(@Param("id") Long id, @Param("now") Instant now);

    @Query("""
            select u from ShortUrl u
            where u.owner.id = :ownerId
              and (:query = '' or lower(u.originalUrl) like concat('%', lower(:query), '%')
                   or lower(u.shortCode) like concat('%', lower(:query), '%'))
              and (:status = 'all'
                   or (:status = 'active' and u.active = true and (u.expiresAt is null or u.expiresAt > :now))
                   or (:status = 'expired' and u.active = true and u.expiresAt is not null and u.expiresAt <= :now)
                   or (:status = 'disabled' and u.active = false))
            order by u.createdAt desc
            """)
    Page<ShortUrl> searchOwned(
            @Param("ownerId") Long ownerId,
            @Param("query") String query,
            @Param("status") String status,
            @Param("now") Instant now,
            Pageable pageable);

    @Query("select count(u) from ShortUrl u where u.owner.id = :ownerId and u.active = true and (u.expiresAt is null or u.expiresAt > :time)")
    long countUsableByOwnerId(@Param("ownerId") Long ownerId, @Param("time") Instant time);

    @Query("select coalesce(sum(u.clickCount), 0) from ShortUrl u where u.owner.id = :ownerId")
    long sumClicksByOwnerId(@Param("ownerId") Long ownerId);

    @Query("select u from ShortUrl u where u.owner.id = :ownerId order by u.clickCount desc, u.createdAt desc")
    List<ShortUrl> findTopByOwnerId(@Param("ownerId") Long ownerId, Pageable pageable);
}
