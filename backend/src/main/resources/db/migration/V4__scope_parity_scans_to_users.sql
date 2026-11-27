ALTER TABLE parity_scans
    ADD COLUMN user_id BIGINT NULL,
    ADD CONSTRAINT fk_parity_scans_user
        FOREIGN KEY (user_id) REFERENCES app_users(id);

CREATE INDEX ix_parity_scans_user_created
    ON parity_scans(user_id, created_at);
