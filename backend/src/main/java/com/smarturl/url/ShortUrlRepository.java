package com.smarturl.url;

import java.util.List;
import java.util.Optional;
import java.time.Instant;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ShortUrlRepository extends JpaRepository<ShortUrl, Long> {
    boolean existsByShortCode(String shortCode);
    Optional<ShortUrl> findByShortCode(String shortCode);
    Optional<ShortUrl> findByIdAndOwnerId(Long id, Long ownerId);
    Page<ShortUrl> findAllByOwnerIdOrderByCreatedAtDesc(Long ownerId, Pageable pageable);
    long countByOwnerId(Long ownerId);
    long countByOwnerIdAndActiveTrue(Long ownerId);
    long countByOwnerIdAndExpiresAtBefore(Long ownerId, java.time.Instant time);

    @Query("select count(u) from ShortUrl u where u.owner.id = :ownerId and u.active = true and (u.expiresAt is null or u.expiresAt > :time)")
    long countUsableByOwnerId(@Param("ownerId") Long ownerId, @Param("time") Instant time);

    @Query("select coalesce(sum(u.clickCount), 0) from ShortUrl u where u.owner.id = :ownerId")
    long sumClicksByOwnerId(@Param("ownerId") Long ownerId);

    @Query("select u from ShortUrl u where u.owner.id = :ownerId order by u.clickCount desc, u.createdAt desc")
    List<ShortUrl> findTopByOwnerId(@Param("ownerId") Long ownerId, Pageable pageable);
}
