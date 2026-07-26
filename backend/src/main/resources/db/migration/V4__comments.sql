CREATE TABLE comments (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    post_id BIGINT NOT NULL,
    parent_id BIGINT,
    author_name VARCHAR(64) NOT NULL,
    author_email VARCHAR(160) NOT NULL,
    content TEXT NOT NULL,
    ip_address VARCHAR(64) NOT NULL,
    ip_display VARCHAR(64) NOT NULL,
    user_agent VARCHAR(500),
    status VARCHAR(24) NOT NULL,
    moderation_verdict VARCHAR(24),
    moderation_risk_level VARCHAR(24),
    moderation_reason VARCHAR(500),
    moderation_provider VARCHAR(120),
    moderated_at DATETIME,
    manual_override BOOLEAN NOT NULL DEFAULT FALSE,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_comments_post FOREIGN KEY (post_id) REFERENCES posts (id) ON DELETE CASCADE,
    CONSTRAINT fk_comments_parent FOREIGN KEY (parent_id) REFERENCES comments (id) ON DELETE SET NULL
);

CREATE INDEX idx_comments_post_status_created ON comments (post_id, status, created_at);
CREATE INDEX idx_comments_status_created ON comments (status, created_at);
CREATE INDEX idx_comments_ip_created ON comments (ip_address, created_at);
