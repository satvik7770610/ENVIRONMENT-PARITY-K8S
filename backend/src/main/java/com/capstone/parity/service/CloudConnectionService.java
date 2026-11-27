package com.capstone.parity.service;

import java.security.SecureRandom;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.capstone.parity.api.CloudConnectionRequests.Create;
import com.capstone.parity.api.CloudConnectionRequests.View;
import com.capstone.parity.persistence.AppUser;
import com.capstone.parity.persistence.CloudConnection;
import com.capstone.parity.persistence.CloudConnectionRepository;

@Service
public class CloudConnectionService {
    private static final Pattern AWS_ACCOUNT = Pattern.compile("\\d{12}");
    private static final Pattern AWS_ROLE_ARN = Pattern.compile("arn:aws:iam::\\d{12}:role/[A-Za-z0-9+=,.@_/-]{1,200}");
    private static final Pattern AWS_REGION = Pattern.compile("[a-z]{2}-[a-z]+-\\d");
    private static final Pattern GCP_PROJECT = Pattern.compile("[a-z][a-z0-9-]{4,28}[a-z0-9]");
    private static final Pattern GCP_WIF_PROVIDER = Pattern.compile("projects/\\d{6,20}/locations/global/workloadIdentityPools/[A-Za-z0-9_-]{2,32}/providers/[A-Za-z0-9_-]{2,32}");
    private static final Pattern GCP_SERVICE_ACCOUNT = Pattern.compile("[A-Za-z0-9._%-]+@[A-Za-z0-9.-]+\\.iam\\.gserviceaccount\\.com");
    private static final SecureRandom RANDOM = new SecureRandom();

    private final CloudConnectionRepository connections;
    private final AwsRoleVerifier awsRoleVerifier;
    private final String awsRuntimeRoleArn;
    private final String awsTemplateUrl;

    public CloudConnectionService(CloudConnectionRepository connections, AwsRoleVerifier awsRoleVerifier,
            @Value("${app.cloud.aws.runtime-role-arn:}") String awsRuntimeRoleArn,
            @Value("${app.cloud.aws.monitoring-template-url:}") String awsTemplateUrl) {
        this.connections = connections;
        this.awsRoleVerifier = awsRoleVerifier;
        this.awsRuntimeRoleArn = awsRuntimeRoleArn;
        this.awsTemplateUrl = awsTemplateUrl;
    }

    @Transactional(readOnly = true)
    public List<View> list(AppUser user) {
        return connections.findAllByUserIdOrderByCreatedAtDesc(user.getId()).stream().map(this::view).toList();
    }

    @Transactional
    public View create(AppUser user, Create request) {
        if (request == null || blank(request.provider()) || blank(request.displayName()) || blank(request.accountId())) {
            throw new IllegalArgumentException("Provider, connection name, and account or project ID are required.");
        }
        String provider = request.provider().trim().toUpperCase(Locale.ROOT);
        String name = request.displayName().trim();
        String accountId = request.accountId().trim();
        if (!List.of("AWS", "GCP").contains(provider)) throw new IllegalArgumentException("Choose AWS or Google Cloud.");
        if (name.length() > 100) throw new IllegalArgumentException("Connection name must be 100 characters or fewer.");
        if (connections.existsByUserIdAndProviderAndAccountId(user.getId(), provider, accountId)) {
            throw new IllegalArgumentException("That cloud account is already added to this user.");
        }

        String roleArn = null, region = null, externalId = null, wifProvider = null, serviceAccount = null;
        if (provider.equals("AWS")) {
            if (!AWS_ACCOUNT.matcher(accountId).matches()) {
                throw new IllegalArgumentException("Enter a 12-digit AWS account ID.");
            }
            if (blank(request.awsRegion()) || !AWS_REGION.matcher(request.awsRegion().trim()).matches()) {
                throw new IllegalArgumentException("Enter a valid AWS region, such as us-east-1.");
            }
            region = request.awsRegion().trim();
            byte[] id = new byte[32]; RANDOM.nextBytes(id);
            externalId = "parity-" + Base64.getUrlEncoder().withoutPadding().encodeToString(id).replace('_', '-');
            String roleName = roleName(externalId);
            roleArn = "arn:aws:iam::" + accountId + ":role/" + roleName;
        } else {
            if (!GCP_PROJECT.matcher(accountId).matches() || blank(request.gcpWifProvider())
                    || !GCP_WIF_PROVIDER.matcher(request.gcpWifProvider().trim()).matches()
                    || blank(request.gcpServiceAccountEmail())
                    || !GCP_SERVICE_ACCOUNT.matcher(request.gcpServiceAccountEmail().trim()).matches()) {
                throw new IllegalArgumentException("Enter a valid Google Cloud project ID, Workload Identity provider resource, and service account email.");
            }
            wifProvider = request.gcpWifProvider().trim();
            serviceAccount = request.gcpServiceAccountEmail().trim();
        }

        CloudConnection saved = connections.save(new CloudConnection(user, provider, name, accountId,
                roleArn, externalId, region, wifProvider, serviceAccount));
        return view(saved);
    }

    @Transactional
    public void delete(AppUser user, long id) {
        CloudConnection connection = connections.findByIdAndUserId(id, user.getId())
                .orElseThrow(() -> new IllegalArgumentException("Cloud connection not found."));
        connections.delete(connection);
    }

    @Transactional
    public View verifyAws(AppUser user, long id) {
        CloudConnection connection = connections.findByIdAndUserId(id, user.getId())
                .orElseThrow(() -> new IllegalArgumentException("Cloud connection not found."));
        if (!connection.getProvider().equals("AWS")) {
            throw new IllegalArgumentException("AWS access verification is only available for AWS accounts.");
        }
        awsRoleVerifier.verify(connection);
        connection.markConnected();
        return view(connection);
    }

    private View view(CloudConnection item) {
        return new View(item.getId(), item.getProvider(), item.getDisplayName(), item.getAccountId(),
                item.getAwsRoleArn(), item.getAwsExternalId(), item.getAwsRegion(), item.getGcpWifProvider(),
                item.getGcpServiceAccountEmail(), item.getConnectionStatus(),
                item.getCreatedAt() == null ? "" : item.getCreatedAt().toString(), quickCreateUrl(item));
    }

    public String awsRuntimeRoleArn() { return awsRuntimeRoleArn; }
    public boolean awsRuntimeIdentityConfigured() {
        return awsRuntimeRoleArn != null && AWS_ROLE_ARN.matcher(awsRuntimeRoleArn.trim()).matches();
    }
    public boolean awsTemplateConfigured() { return validAwsTemplateUrl(); }

    private String quickCreateUrl(CloudConnection item) {
        if (!item.getProvider().equals("AWS") || !awsRuntimeIdentityConfigured() || !validAwsTemplateUrl()) return "";
        String region = item.getAwsRegion();
        String roleName = roleName(item.getAwsExternalId());
        return "https://" + region + ".console.aws.amazon.com/cloudformation/home?region=" + encode(region)
                + "#/stacks/create/review?templateURL=" + encode(awsTemplateUrl.trim())
                + "&stackName=" + encode(roleName)
                + "&param_ParityRuntimeRoleArn=" + encode(awsRuntimeRoleArn.trim())
                + "&param_ParityRoleName=" + encode(roleName)
                + "&param_ExternalId=" + encode(item.getAwsExternalId());
    }

    private String roleName(String externalId) {
        String suffix = externalId.substring("parity-".length(), "parity-".length() + 12);
        return "ParityMonitoring-" + suffix;
    }

    private boolean validAwsTemplateUrl() {
        if (blank(awsTemplateUrl)) return false;
        try {
            URI uri = URI.create(awsTemplateUrl.trim());
            String host = uri.getHost();
            return "https".equalsIgnoreCase(uri.getScheme()) && uri.getUserInfo() == null
                    && uri.getQuery() == null && uri.getFragment() == null && uri.getPath() != null
                    && !uri.getPath().isBlank() && host != null && host.endsWith(".amazonaws.com")
                    && (host.startsWith("s3.") || host.contains(".s3."));
        } catch (IllegalArgumentException exception) { return false; }
    }

    private String encode(String value) { return URLEncoder.encode(value, StandardCharsets.UTF_8).replace("+", "%20"); }
    private boolean blank(String value) { return value == null || value.isBlank(); }
}
