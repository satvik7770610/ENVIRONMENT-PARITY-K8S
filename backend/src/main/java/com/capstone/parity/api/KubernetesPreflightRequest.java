package com.capstone.parity.api;

public record KubernetesPreflightRequest(
        String applicationName,
        String environment,
        String manifestYaml
) {
}
