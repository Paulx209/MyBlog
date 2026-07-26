CREATE TABLE post_read_events (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    post_id BIGINT NOT NULL,
    ip_address VARCHAR(64) NOT NULL,
    user_agent VARCHAR(500),
    counted BOOLEAN NOT NULL DEFAULT TRUE,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_post_read_events_post FOREIGN KEY (post_id) REFERENCES posts (id) ON DELETE CASCADE
);

CREATE INDEX idx_post_read_events_post_created ON post_read_events (post_id, created_at);
CREATE INDEX idx_post_read_events_counted_created ON post_read_events (counted, created_at);
CREATE INDEX idx_post_read_events_dedupe ON post_read_events (post_id, ip_address, counted, created_at);

CREATE TABLE activity_logs (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    action_type VARCHAR(48) NOT NULL,
    target_type VARCHAR(48) NOT NULL,
    target_id BIGINT,
    title VARCHAR(220) NOT NULL,
    summary VARCHAR(500),
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_activity_logs_created ON activity_logs (created_at);
CREATE INDEX idx_activity_logs_target ON activity_logs (target_type, target_id);
