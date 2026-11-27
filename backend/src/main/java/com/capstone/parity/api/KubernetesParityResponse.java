
package com.capstone.parity.api;

import java.util.List;

public record KubernetesParityResponse(
        String applicationName,
        String sourceEnvironment,
        String targetEnvironment,
        boolean parityAchieved,
        int riskScore,
        String riskLevel,
        int resourcesCompared,
        List<ParityFinding> findings,
        String disclaimer
) {
    public record ParityFinding(
            String ruleId,
            String resource,
            String path,
            String type,
            String severity,
            int riskWeight,
            String message,
            String recommendation
    ) {
    }
}
