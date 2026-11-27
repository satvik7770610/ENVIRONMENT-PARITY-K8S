package com.capstone.parity.api;

import java.util.List;

public record DeploymentReadinessResponse(
        String applicationName,
        String repositoryUrl,
        String branch,
        String readiness,
        int riskScore,
        String summary,
        List<Finding> findings,
        List<String> deploymentSteps,
        List<String> validationCommands,
        List<String> reviewedFiles,
        int repositoryFilesFetched,
        String disclaimer) {

    public record Finding(
            String severity,
            String filePath,
            String issue,
            String failureImpact,
            String recommendation,
            String correctedCode) {}
}
