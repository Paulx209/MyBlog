CREATE TABLE presence_status_snapshot (
    id BIGINT PRIMARY KEY,
    last_seen_at DATETIME,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
);

CREATE TABLE presence_activities (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    snapshot_id BIGINT NOT NULL,
    activity_type VARCHAR(48) NOT NULL,
    label VARCHAR(160) NOT NULL,
    detail VARCHAR(160),
    sort_order INT NOT NULL,
    CONSTRAINT fk_presence_activities_snapshot FOREIGN KEY (snapshot_id)
        REFERENCES presence_status_snapshot (id) ON DELETE CASCADE
);

CREATE TABLE presence_viewer_heartbeats (
    visitor_id VARCHAR(96) PRIMARY KEY,
    last_seen_at DATETIME NOT NULL
);
