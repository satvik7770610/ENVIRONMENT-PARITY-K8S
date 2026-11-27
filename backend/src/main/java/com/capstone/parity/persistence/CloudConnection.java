package com.capstone.parity.persistence;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

@Entity
@Table(name = "cloud_connections", uniqueConstraints = @UniqueConstraint(
        name = "uq_cloud_connections_user_provider_account", columnNames = {"user_id", "provider", "account_id"}))
public class CloudConnection {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private AppUser user;

    @Column(nullable = false, length = 24)
    private String provider;

    @Column(name = "display_name", nullable = false, length = 100)
    private String displayName;

    @Column(name = "account_id", nullable = false, length = 160)
    private String accountId;

    @Column(name = "aws_role_arn", length = 255)
    private String awsRoleArn;

    @Column(name = "aws_external_id", length = 100)
    private String awsExternalId;

    @Column(name = "aws_region", length = 40)
    private String awsRegion;

    @Column(name = "gcp_wif_provider", length = 255)
    private String gcpWifProvider;

    @Column(name = "gcp_service_account_email", length = 255)
    private String gcpServiceAccountEmail;

    @Column(name = "connection_status", nullable = false, length = 32)
    private String connectionStatus = "SETUP_REQUIRED";

    @Column(name = "created_at", insertable = false, updatable = false)
    private Instant createdAt;

    protected CloudConnection() {}

    public CloudConnection(AppUser user, String provider, String displayName, String accountId,
            String awsRoleArn, String awsExternalId, String awsRegion,
            String gcpWifProvider, String gcpServiceAccountEmail) {
        this.user = user;
        this.provider = provider;
        this.displayName = displayName;
        this.accountId = accountId;
        this.awsRoleArn = awsRoleArn;
        this.awsExternalId = awsExternalId;
        this.awsRegion = awsRegion;
        this.gcpWifProvider = gcpWifProvider;
        this.gcpServiceAccountEmail = gcpServiceAccountEmail;
    }

    public Long getId() { return id; }
    public AppUser getUser() { return user; }
    public String getProvider() { return provider; }
    public String getDisplayName() { return displayName; }
    public String getAccountId() { return accountId; }
    public String getAwsRoleArn() { return awsRoleArn; }
    public String getAwsExternalId() { return awsExternalId; }
    public String getAwsRegion() { return awsRegion; }
    public String getGcpWifProvider() { return gcpWifProvider; }
    public String getGcpServiceAccountEmail() { return gcpServiceAccountEmail; }
    public String getConnectionStatus() { return connectionStatus; }
    public Instant getCreatedAt() { return createdAt; }
    public void markConnected() { this.connectionStatus = "CONNECTED"; }
}
