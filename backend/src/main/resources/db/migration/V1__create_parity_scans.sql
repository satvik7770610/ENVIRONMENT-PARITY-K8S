CREATE TABLE parity_scans (
 id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
 application_name VARCHAR(160) NOT NULL,
 source_environment VARCHAR(80) NOT NULL,
 target_environment VARCHAR(80) NOT NULL,
 risk_score INT NOT NULL,
 risk_level VARCHAR(20) NOT NULL,
 findings_json JSON NOT NULL,
 expected_json JSON NOT NULL,
 actual_json JSON NOT NULL,
 created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
