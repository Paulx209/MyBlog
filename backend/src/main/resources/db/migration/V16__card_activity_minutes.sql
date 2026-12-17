CREATE TABLE presence_minutes (
    observed_minute DATETIME NOT NULL PRIMARY KEY,
    category VARCHAR(16) NOT NULL
);
ALTER TABLE presence_activities ADD COLUMN artwork TEXT NULL;
ALTER TABLE presence_status_snapshot ADD COLUMN share_music BOOLEAN NOT NULL DEFAULT FALSE;
