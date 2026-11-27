package com.capstone.parity.api;

public final class CloudConnectionRequests {
    private CloudConnectionRequests() {}

    public record Create(
            String provider,
            String displayName,
            String accountId,
            String awsRegion,
            String gcpWifProvider,
            String gcpServiceAccountEmail) {}

    public record View(
            long id,
            String provider,
            String displayName,
            String accountId,
            String awsRoleArn,
            String awsExternalId,
            String awsRegion,
            String gcpWifProvider,
            String gcpServiceAccountEmail,
            String status,
            String createdAt,
            String awsQuickCreateUrl) {}

    public record Setup(String awsRuntimeRoleArn, boolean awsRuntimeIdentityConfigured,
            boolean awsTemplateConfigured) {}
}
