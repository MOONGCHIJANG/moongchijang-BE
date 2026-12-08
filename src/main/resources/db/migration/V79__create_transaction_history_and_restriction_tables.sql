CREATE TABLE organizer_transaction_histories
(
    id                BIGINT AUTO_INCREMENT PRIMARY KEY,
    organizer_user_id BIGINT      NOT NULL,
    group_buy_id      BIGINT      NOT NULL,
    outcome           VARCHAR(30) NOT NULL,
    occurred_at       DATETIME    NOT NULL,
    created_at        DATETIME    NOT NULL,
    updated_at        DATETIME    NOT NULL,
    CONSTRAINT fk_organizer_transaction_histories_organizer
        FOREIGN KEY (organizer_user_id) REFERENCES users (id),
    CONSTRAINT fk_organizer_transaction_histories_group_buy
        FOREIGN KEY (group_buy_id) REFERENCES group_buys (id),
    CONSTRAINT uk_organizer_transaction_histories_group_buy
        UNIQUE (group_buy_id)
);

CREATE INDEX idx_organizer_transaction_histories_organizer_occurred
    ON organizer_transaction_histories (organizer_user_id, occurred_at);

CREATE TABLE unpaid_histories
(
    id                     BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id                BIGINT   NOT NULL,
    group_buy_id           BIGINT   NOT NULL,
    settlement_transfer_id BIGINT   NOT NULL,
    occurred_at            DATETIME NOT NULL,
    created_at             DATETIME NOT NULL,
    updated_at             DATETIME NOT NULL,
    CONSTRAINT fk_unpaid_histories_user
        FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT fk_unpaid_histories_group_buy
        FOREIGN KEY (group_buy_id) REFERENCES group_buys (id),
    CONSTRAINT fk_unpaid_histories_settlement_transfer
        FOREIGN KEY (settlement_transfer_id) REFERENCES settlement_transfers (id),
    CONSTRAINT uk_unpaid_histories_settlement_transfer
        UNIQUE (settlement_transfer_id)
);

CREATE INDEX idx_unpaid_histories_user_occurred
    ON unpaid_histories (user_id, occurred_at);

CREATE TABLE user_transaction_restrictions
(
    id                  BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id             BIGINT       NOT NULL,
    restriction_type    VARCHAR(30)  NOT NULL,
    reason              VARCHAR(50)  NOT NULL,
    status              VARCHAR(20)  NOT NULL,
    triggered_at        DATETIME     NOT NULL,
    released_at         DATETIME     NULL,
    released_by_user_id BIGINT       NULL,
    release_reason      VARCHAR(500) NULL,
    created_at          DATETIME     NOT NULL,
    updated_at          DATETIME     NOT NULL,
    CONSTRAINT fk_user_transaction_restrictions_user
        FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT fk_user_transaction_restrictions_released_by
        FOREIGN KEY (released_by_user_id) REFERENCES users (id)
);

CREATE INDEX idx_user_transaction_restrictions_user_status
    ON user_transaction_restrictions (user_id, status);
CREATE INDEX idx_user_transaction_restrictions_status_type
    ON user_transaction_restrictions (status, restriction_type);
