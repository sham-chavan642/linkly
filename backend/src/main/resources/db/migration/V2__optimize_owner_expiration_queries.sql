ALTER TABLE short_urls
    DROP INDEX idx_short_urls_expiration,
    ADD INDEX idx_short_urls_owner_active_expiration (owner_id, active, expires_at);
