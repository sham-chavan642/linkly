ALTER TABLE click_events
    ADD COLUMN event_id CHAR(36) NULL AFTER url_id,
    ADD UNIQUE INDEX uk_click_events_event_id (event_id);

UPDATE click_events
SET event_id = LOWER(CONCAT(
    LPAD(HEX(RANDOM_BYTES(4)), 8, '0'), '-',
    LPAD(HEX(RANDOM_BYTES(2)), 4, '0'), '-',
    LPAD(HEX(RANDOM_BYTES(2)), 4, '0'), '-',
    LPAD(HEX(RANDOM_BYTES(2)), 4, '0'), '-',
    LPAD(HEX(RANDOM_BYTES(6)), 12, '0')
))
WHERE event_id IS NULL;

ALTER TABLE click_events
    MODIFY COLUMN event_id CHAR(36) NOT NULL;
