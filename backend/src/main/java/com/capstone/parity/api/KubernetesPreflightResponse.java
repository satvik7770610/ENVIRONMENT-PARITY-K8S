package com.capstone.parity.api;

import java.util.List;

public record KubernetesPreflightResponse(
        String applicationName,
        String environment,
        int resourcesAnalyzed,
        String readiness,
        int riskScore,
        List<Finding> findings,
        String disclaimer
) {
    public record Finding(
            String ruleId,
            String severity,
            String resource,
            String path,
            String message,
            String recommendation
    ) {
    }
}
