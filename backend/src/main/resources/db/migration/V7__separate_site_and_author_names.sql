ALTER TABLE site_profile
    ADD COLUMN site_name VARCHAR(80) NULL AFTER id;

UPDATE site_profile
SET site_name = display_name
WHERE site_name IS NULL OR TRIM(site_name) = '';

ALTER TABLE site_profile
    MODIFY site_name VARCHAR(80) NOT NULL;
