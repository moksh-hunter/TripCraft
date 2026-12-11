CREATE TABLE trip_member (
    trip_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    role VARCHAR(10) NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    joined_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    version BIGINT NOT NULL DEFAULT 0,
    PRIMARY KEY (trip_id,user_id),
    CONSTRAINT fk_member_trip FOREIGN KEY (trip_id) REFERENCES trip(id),
    CONSTRAINT fk_member_user FOREIGN KEY (user_id) REFERENCES app_user(id),
    CONSTRAINT ck_member_role CHECK (role IN ('EDITOR','VIEWER')),
    INDEX ix_member_access (user_id,active,trip_id)
) ENGINE=InnoDB DEFAULT CHARACTER SET utf8mb4;

CREATE TABLE trip_invitation (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    trip_id BIGINT NOT NULL,
    recipient VARCHAR(254) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_bin NOT NULL,
    token_digest CHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    role VARCHAR(10) NOT NULL,
    state VARCHAR(12) NOT NULL DEFAULT 'PENDING',
    expires_at DATETIME(6) NOT NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    responded_at DATETIME(6) NULL,
    CONSTRAINT fk_invitation_trip FOREIGN KEY (trip_id) REFERENCES trip(id),
    CONSTRAINT ck_invitation_role CHECK (role IN ('EDITOR','VIEWER')),
    CONSTRAINT ck_invitation_state CHECK (state IN ('PENDING','ACCEPTED','REJECTED','REVOKED')),
    UNIQUE KEY uq_invitation_digest (token_digest),
    INDEX ix_invitation_inbox (recipient,state,expires_at,id),
    INDEX ix_invitation_trip (trip_id,id)
) ENGINE=InnoDB DEFAULT CHARACTER SET utf8mb4;

ALTER TABLE expense
    ADD COLUMN payer_id BIGINT NULL,
    ADD COLUMN split_method VARCHAR(12) NULL,
    ADD UNIQUE KEY uq_expense_parent_ref (id,trip_id),
    ADD CONSTRAINT fk_expense_payer FOREIGN KEY (payer_id) REFERENCES app_user(id),
    ADD CONSTRAINT ck_expense_split CHECK (
        (payer_id IS NULL AND split_method IS NULL) OR
        (payer_id IS NOT NULL AND split_method IS NOT NULL AND kind='ACTUAL'
            AND split_method IN ('EQUAL','EXACT','PERCENTAGE','SELECTED'))
    );

CREATE TABLE expense_share (
    expense_id BIGINT NOT NULL,
    trip_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    amount DECIMAL(19,4) NOT NULL,
    PRIMARY KEY (expense_id,user_id),
    CONSTRAINT fk_share_expense FOREIGN KEY (expense_id,trip_id) REFERENCES expense(id,trip_id),
    CONSTRAINT fk_share_user FOREIGN KEY (user_id) REFERENCES app_user(id),
    CONSTRAINT ck_share_amount CHECK (amount>=0 AND amount=ROUND(amount,2)),
    INDEX ix_share_trip (trip_id,user_id,expense_id)
) ENGINE=InnoDB DEFAULT CHARACTER SET utf8mb4;

CREATE TABLE settlement (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    trip_id BIGINT NOT NULL,
    payer_id BIGINT NOT NULL,
    recipient_id BIGINT NOT NULL,
    recorded_by BIGINT NOT NULL,
    amount DECIMAL(19,4) NOT NULL,
    submission_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    recorded_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    reversed_at DATETIME(6) NULL,
    reversed_by BIGINT NULL,
    CONSTRAINT fk_settlement_trip FOREIGN KEY (trip_id) REFERENCES trip(id),
    CONSTRAINT fk_settlement_payer FOREIGN KEY (payer_id) REFERENCES app_user(id),
    CONSTRAINT fk_settlement_recipient FOREIGN KEY (recipient_id) REFERENCES app_user(id),
    CONSTRAINT fk_settlement_recorder FOREIGN KEY (recorded_by) REFERENCES app_user(id),
    CONSTRAINT fk_settlement_reverser FOREIGN KEY (reversed_by) REFERENCES app_user(id),
    CONSTRAINT ck_settlement_parties CHECK (payer_id<>recipient_id),
    CONSTRAINT ck_settlement_amount CHECK (amount>0 AND amount=ROUND(amount,2)),
    CONSTRAINT ck_settlement_reversal CHECK ((reversed_at IS NULL)=(reversed_by IS NULL)),
    UNIQUE KEY uq_settlement_submission (trip_id,submission_id),
    INDEX ix_settlement_trip (trip_id,id)
) ENGINE=InnoDB DEFAULT CHARACTER SET utf8mb4;

CREATE TABLE notification (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    trip_id BIGINT NULL,
    kind VARCHAR(32) NOT NULL,
    event_key VARCHAR(150) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    read_at DATETIME(6) NULL,
    CONSTRAINT fk_notification_user FOREIGN KEY (user_id) REFERENCES app_user(id),
    CONSTRAINT fk_notification_trip FOREIGN KEY (trip_id) REFERENCES trip(id),
    UNIQUE KEY uq_notification_event (user_id,event_key),
    INDEX ix_notification_inbox (user_id,read_at,id)
) ENGINE=InnoDB DEFAULT CHARACTER SET utf8mb4;
