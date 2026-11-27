package com.capstone.parity.api;
import java.util.List;
public record ContainerRiskResponse(
    String applicationName,
    int overallRiskScore,
    String riskLevel,
    List<RiskFinding> findings,
    ContainerSummary containerSummary,
    String disclaimer
) {
    public record RiskFinding(
        String ruleId,
        String category,
        String severity,
        int riskWeight,
        String message,
        String recommendation
    ) {}
    public record ContainerSummary(
        String image,
        boolean hasResourceLimits,
        boolean hasResourceRequests,
        boolean hasReadinessProbe,
        boolean hasLivenessProbe,
        boolean hasSecurityContext,
        boolean runAsNonRoot,
        boolean readOnlyRootFilesystem,
        boolean privileged,
        int portCount
    ) {}
}
