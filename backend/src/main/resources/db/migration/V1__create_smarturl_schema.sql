CREATE TABLE users (
    id BIGINT NOT NULL AUTO_INCREMENT,
    full_name VARCHAR(80) NOT NULL,
    email VARCHAR(254) NOT NULL,
    password_hash VARCHAR(100) NOT NULL,
    token_version INT NOT NULL DEFAULT 0,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_users_email UNIQUE (email)
) ENGINE=InnoDB;

CREATE TABLE short_urls (
    id BIGINT NOT NULL AUTO_INCREMENT,
    owner_id BIGINT NOT NULL,
    original_url VARCHAR(2048) NOT NULL,
    short_code VARCHAR(40) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    click_count BIGINT NOT NULL DEFAULT 0,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    expires_at DATETIME(6) NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_short_urls_code UNIQUE (short_code),
    CONSTRAINT fk_short_urls_owner FOREIGN KEY (owner_id) REFERENCES users (id),
    INDEX idx_short_urls_owner_created (owner_id, created_at),
    INDEX idx_short_urls_expiration (expires_at)
) ENGINE=InnoDB;

CREATE TABLE click_events (
    id BIGINT NOT NULL AUTO_INCREMENT,
    url_id BIGINT NOT NULL,
    clicked_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_click_events_url FOREIGN KEY (url_id) REFERENCES short_urls (id) ON DELETE CASCADE,
    INDEX idx_click_events_url_time (url_id, clicked_at),
    INDEX idx_click_events_time (clicked_at)
) ENGINE=InnoDB;
