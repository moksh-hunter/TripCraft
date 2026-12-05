CREATE TABLE app_user (
    id BIGINT NOT NULL AUTO_INCREMENT,
    normalized_email VARCHAR(254) COLLATE utf8mb4_0900_bin NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    display_name VARCHAR(100) NOT NULL,
    created_at TIMESTAMP(6) NOT NULL,
    updated_at TIMESTAMP(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uq_app_user_normalized_email UNIQUE (normalized_email),
    CONSTRAINT ck_app_user_email_normalized CHECK (normalized_email = LOWER(TRIM(normalized_email))),
    CONSTRAINT ck_app_user_nonblank CHECK (CHAR_LENGTH(TRIM(password_hash)) > 0 AND CHAR_LENGTH(TRIM(display_name)) > 0)
) ENGINE=InnoDB DEFAULT CHARACTER SET utf8mb4;

CREATE TABLE trip (
    id BIGINT NOT NULL AUTO_INCREMENT,
    owner_id BIGINT NOT NULL,
    name VARCHAR(120) NOT NULL,
    destination_label VARCHAR(150) NOT NULL,
    destination_country_code CHAR(2) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    currency_code CHAR(3) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    zone_id VARCHAR(64) NOT NULL,
    start_date DATE NOT NULL,
    end_date DATE NOT NULL,
    budget DECIMAL(19,4) NOT NULL,
    status VARCHAR(16) NOT NULL,
    version BIGINT NOT NULL,
    created_at TIMESTAMP(6) NOT NULL,
    updated_at TIMESTAMP(6) NOT NULL,
    PRIMARY KEY (id),
    INDEX ix_trip_owner_start (owner_id, start_date, id),
    CONSTRAINT fk_trip_owner FOREIGN KEY (owner_id) REFERENCES app_user (id) ON DELETE RESTRICT,
    CONSTRAINT ck_trip_dates CHECK (end_date >= start_date),
    CONSTRAINT ck_trip_budget CHECK (budget >= 0 AND budget = ROUND(budget, 2)),
    CONSTRAINT ck_trip_status CHECK (status IN ('PLANNED', 'IN_PROGRESS', 'COMPLETED', 'CANCELLED')),
    CONSTRAINT ck_trip_country_currency CHECK (
        REGEXP_LIKE(destination_country_code, '^[A-Z]{2}$', 'c') AND
        ((destination_country_code = 'IN' AND currency_code = 'INR') OR
         (destination_country_code <> 'IN' AND currency_code = 'USD'))
    )
) ENGINE=InnoDB DEFAULT CHARACTER SET utf8mb4;
