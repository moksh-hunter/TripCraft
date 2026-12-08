ALTER TABLE app_user ADD COLUMN version BIGINT NOT NULL DEFAULT 0;

ALTER TABLE trip
    ADD COLUMN notes VARCHAR(2000) NOT NULL DEFAULT '',
    ADD COLUMN archived_at TIMESTAMP(6) NULL DEFAULT NULL,
    ADD INDEX ix_trip_owner_archive_start (owner_id, archived_at, start_date, id);
