ALTER TABLE trip
    ADD COLUMN latitude DECIMAL(8,6) NULL,
    ADD COLUMN longitude DECIMAL(9,6) NULL,
    ADD CONSTRAINT ck_trip_coordinates_1 CHECK (
        (latitude IS NULL AND longitude IS NULL) OR
        (latitude IS NOT NULL AND longitude IS NOT NULL AND latitude BETWEEN -90 AND 90 AND longitude BETWEEN -180 AND 180)
    );

ALTER TABLE activity
    ADD COLUMN latitude DECIMAL(8,6) NULL,
    ADD COLUMN longitude DECIMAL(9,6) NULL,
    ADD CONSTRAINT ck_activity_coordinates_1 CHECK (
        (latitude IS NULL AND longitude IS NULL) OR
        (latitude IS NOT NULL AND longitude IS NOT NULL AND latitude BETWEEN -90 AND 90 AND longitude BETWEEN -180 AND 180)
    );

ALTER TABLE accommodation
    ADD COLUMN latitude DECIMAL(8,6) NULL,
    ADD COLUMN longitude DECIMAL(9,6) NULL,
    ADD CONSTRAINT ck_accommodation_coordinates_1 CHECK (
        (latitude IS NULL AND longitude IS NULL) OR
        (latitude IS NOT NULL AND longitude IS NOT NULL AND latitude BETWEEN -90 AND 90 AND longitude BETWEEN -180 AND 180)
    );

ALTER TABLE transportation
    ADD COLUMN origin_latitude DECIMAL(8,6) NULL,
    ADD COLUMN origin_longitude DECIMAL(9,6) NULL,
    ADD COLUMN destination_latitude DECIMAL(8,6) NULL,
    ADD COLUMN destination_longitude DECIMAL(9,6) NULL,
    ADD CONSTRAINT ck_transportation_coordinates_1 CHECK (
        (origin_latitude IS NULL AND origin_longitude IS NULL) OR
        (origin_latitude IS NOT NULL AND origin_longitude IS NOT NULL AND origin_latitude BETWEEN -90 AND 90 AND origin_longitude BETWEEN -180 AND 180)
    ),
    ADD CONSTRAINT ck_transportation_coordinates_2 CHECK (
        (destination_latitude IS NULL AND destination_longitude IS NULL) OR
        (destination_latitude IS NOT NULL AND destination_longitude IS NOT NULL AND destination_latitude BETWEEN -90 AND 90 AND destination_longitude BETWEEN -180 AND 180)
    );

CREATE TABLE travel_preference (
    user_id BIGINT NOT NULL,
    pace VARCHAR(16) NOT NULL,
    travel_style VARCHAR(20) NOT NULL,
    budget_style VARCHAR(16) NOT NULL,
    categories VARCHAR(120) NOT NULL,
    dietary VARCHAR(20) NOT NULL,
    accessibility VARCHAR(300) NOT NULL,
    version BIGINT NOT NULL,
    updated_at TIMESTAMP(6) NOT NULL,
    PRIMARY KEY (user_id),
    CONSTRAINT fk_preference_user FOREIGN KEY (user_id) REFERENCES app_user (id),
    CONSTRAINT ck_preference_pace CHECK (pace IN ('UNSET','RELAXED','BALANCED','ACTIVE')),
    CONSTRAINT ck_preference_style CHECK (travel_style IN ('UNSET','CULTURE','NATURE','ADVENTURE','FOOD')),
    CONSTRAINT ck_preference_budget CHECK (budget_style IN ('UNSET','ECONOMY','BALANCED','PREMIUM')),
    CONSTRAINT ck_preference_dietary CHECK (dietary IN ('UNSET','VEGETARIAN','JAIN','VEGAN','OTHER'))
) ENGINE=InnoDB DEFAULT CHARACTER SET utf8mb4;
