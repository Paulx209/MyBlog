ALTER TABLE posts
    ADD COLUMN read_count BIGINT NOT NULL DEFAULT 0;

UPDATE posts
SET read_count = (
    SELECT COUNT(*)
    FROM post_read_events read_event
    WHERE read_event.post_id = posts.id
      AND read_event.counted = TRUE
);

ALTER TABLE post_read_events
    ADD COLUMN dedupe_bucket BIGINT NULL;

CREATE UNIQUE INDEX uk_post_read_events_dedupe_bucket
    ON post_read_events (post_id, ip_address, dedupe_bucket);

CREATE INDEX idx_post_read_events_retention
    ON post_read_events (created_at, id);
