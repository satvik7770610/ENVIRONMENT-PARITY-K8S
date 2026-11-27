package com.capstone.parity.service;

import org.springframework.stereotype.Service;

import com.capstone.parity.persistence.CloudConnection;

import software.amazon.awssdk.auth.credentials.DefaultCredentialsProvider;
import software.amazon.awssdk.core.exception.SdkClientException;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.sts.StsClient;
import software.amazon.awssdk.services.sts.model.AssumeRoleRequest;
import software.amazon.awssdk.services.sts.model.StsException;

@Service
public class AwsRoleVerifier {
    public void verify(CloudConnection connection) {
        try (StsClient sts = StsClient.builder()
                .region(Region.of(connection.getAwsRegion()))
                .credentialsProvider(DefaultCredentialsProvider.create())
                .build()) {
            var response = sts.assumeRole(AssumeRoleRequest.builder()
                    .roleArn(connection.getAwsRoleArn())
                    .roleSessionName("parity-verify-" + connection.getId())
                    .externalId(connection.getAwsExternalId())
                    .durationSeconds(900)
                    .build());
            if (response.credentials() == null || response.credentials().sessionToken().isBlank()) {
                throw new IllegalStateException("AWS STS did not return temporary role credentials.");
            }
        } catch (StsException | SdkClientException exception) {
            throw new IllegalStateException("AWS could not verify the role. Confirm the CloudFormation stack completed, the backend runtime role has sts:AssumeRole permission, and the role trust policy matches this connection's external ID.", exception);
        }
    }
}
