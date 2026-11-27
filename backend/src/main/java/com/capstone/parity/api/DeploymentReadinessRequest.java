package com.capstone.parity.api;

import java.util.List;

public record DeploymentReadinessRequest(
        String applicationName,
        String repositoryUrl,
        String branch,
        List<DeploymentFile> files) {

    public record DeploymentFile(String path, String content) {}
}
