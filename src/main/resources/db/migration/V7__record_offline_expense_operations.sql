CREATE TABLE offline_expense_operation (
    trip_id BIGINT NOT NULL,
    operation_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    actor_id BIGINT NOT NULL,
    payload_digest BINARY(32) NOT NULL,
    applied_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (trip_id, operation_id),
    CONSTRAINT fk_offline_expense_trip FOREIGN KEY (trip_id) REFERENCES trip (id),
    CONSTRAINT fk_offline_expense_actor FOREIGN KEY (actor_id) REFERENCES app_user (id)
) ENGINE=InnoDB DEFAULT CHARACTER SET utf8mb4;
