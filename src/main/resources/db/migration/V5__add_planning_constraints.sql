ALTER TABLE trip
    ADD COLUMN emergency_reserve DECIMAL(19,4) NOT NULL DEFAULT 0,
    ADD CONSTRAINT ck_trip_emergency_reserve CHECK (
        emergency_reserve BETWEEN 0 AND budget AND emergency_reserve = ROUND(emergency_reserve, 2)
    );

ALTER TABLE activity
    ADD COLUMN route_locked BIT(1) NOT NULL DEFAULT b'0';
