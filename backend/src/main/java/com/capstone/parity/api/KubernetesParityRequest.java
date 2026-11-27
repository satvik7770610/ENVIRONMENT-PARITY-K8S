
package com.capstone.parity.api;

public record KubernetesParityRequest(
        String applicationName,
        String sourceEnvironment,
        String targetEnvironment,
        String sourceYaml,
        String targetYaml
) {
}
