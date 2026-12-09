ALTER TABLE organizer_settlement_accounts
    ADD COLUMN account_number_hash VARCHAR(64) NULL;

CREATE INDEX idx_organizer_settlement_accounts_bank_account_hash
    ON organizer_settlement_accounts (bank_code, account_number_hash);
