CREATE TABLE cloud_connections (
    id BIGINT NOT NULL AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    provider VARCHAR(24) NOT NULL,
    display_name VARCHAR(100) NOT NULL,
    account_id VARCHAR(160) NOT NULL,
    aws_role_arn VARCHAR(255) NULL,
    aws_external_id VARCHAR(100) NULL,
    aws_region VARCHAR(40) NULL,
    gcp_wif_provider VARCHAR(255) NULL,
    gcp_service_account_email VARCHAR(255) NULL,
    connection_status VARCHAR(32) NOT NULL DEFAULT 'SETUP_REQUIRED',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT fk_cloud_connections_user FOREIGN KEY (user_id) REFERENCES app_users(id) ON DELETE CASCADE,
    CONSTRAINT uq_cloud_connections_user_provider_account UNIQUE (user_id, provider, account_id)
);
