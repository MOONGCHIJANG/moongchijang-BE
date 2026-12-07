CREATE TABLE organizer_identity_verifications
(
    user_id                  BIGINT       NOT NULL,
    provider                 VARCHAR(30)  NOT NULL,
    provider_verification_id VARCHAR(100) NOT NULL,
    verified_name_encrypted  VARCHAR(512) NOT NULL,
    ci_hash                  VARCHAR(64)  NULL,
    verified_at              DATETIME     NOT NULL,
    created_at               DATETIME     NOT NULL,
    updated_at               DATETIME     NOT NULL,
    PRIMARY KEY (user_id),
    CONSTRAINT fk_organizer_identity_verifications_user_id
        FOREIGN KEY (user_id) REFERENCES users (id)
);

CREATE TABLE organizer_agreements
(
    user_id                                BIGINT   NOT NULL,
    personal_use_agreed_at                 DATETIME NULL,
    no_additional_fee_agreed_at            DATETIME NULL,
    settlement_account_disclosure_agreed_at DATETIME NULL,
    created_at                             DATETIME NOT NULL,
    updated_at                             DATETIME NOT NULL,
    PRIMARY KEY (user_id),
    CONSTRAINT fk_organizer_agreements_user_id
        FOREIGN KEY (user_id) REFERENCES users (id)
);

CREATE TABLE organizer_settlement_accounts
(
    user_id                       BIGINT       NOT NULL,
    bank_code                     VARCHAR(20)  NOT NULL,
    account_number_encrypted      VARCHAR(512) NOT NULL,
    account_holder_name_encrypted VARCHAR(512) NOT NULL,
    provider                      VARCHAR(30)  NOT NULL,
    provider_verification_id      VARCHAR(100) NOT NULL,
    verified_at                   DATETIME     NOT NULL,
    created_at                    DATETIME     NOT NULL,
    updated_at                    DATETIME     NOT NULL,
    PRIMARY KEY (user_id),
    CONSTRAINT fk_organizer_settlement_accounts_user_id
        FOREIGN KEY (user_id) REFERENCES users (id)
);
