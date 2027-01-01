CREATE TABLE analytics_visitors (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    visitor_key CHAR(36) NOT NULL UNIQUE,
    first_seen DATETIME(3) NOT NULL,
    last_seen DATETIME(3) NOT NULL
);
CREATE INDEX idx_visitor_last ON analytics_visitors(last_seen);

CREATE TABLE analytics_pages (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    visitor_id BIGINT NOT NULL,
    view_key CHAR(36) NOT NULL,
    visit_key CHAR(36) NOT NULL,
    page_path VARCHAR(300) NOT NULL,
    started_at DATETIME(3) NOT NULL,
    last_seen DATETIME(3) NOT NULL,
    active_seconds INT NOT NULL DEFAULT 0,
    progress INT NOT NULL DEFAULT 0,
    revision INT NOT NULL,
    visible BOOLEAN NOT NULL,
    client_ip VARCHAR(64) NOT NULL,
    country VARCHAR(80) NOT NULL,
    province VARCHAR(80) NOT NULL,
    city VARCHAR(80) NOT NULL,
    isp VARCHAR(120) NOT NULL,
    device VARCHAR(20) NOT NULL,
    os_name VARCHAR(40) NOT NULL,
    browser VARCHAR(40) NOT NULL,
    screen_size VARCHAR(16) NOT NULL,
    referrer_host VARCHAR(253) NOT NULL,
    outbound_host VARCHAR(253) NOT NULL,
    CONSTRAINT fk_analytics_visitor FOREIGN KEY (visitor_id) REFERENCES analytics_visitors(id),
    CONSTRAINT uk_analytics_view UNIQUE (visitor_id, view_key)
);
CREATE INDEX idx_analytics_range ON analytics_pages(started_at, visitor_id);
CREATE INDEX idx_analytics_visit ON analytics_pages(visit_key, id);
CREATE INDEX idx_analytics_history ON analytics_pages(visitor_id, last_seen, id);
CREATE INDEX idx_analytics_online ON analytics_pages(last_seen, visible);
CREATE INDEX idx_analytics_path ON analytics_pages(page_path, started_at);
