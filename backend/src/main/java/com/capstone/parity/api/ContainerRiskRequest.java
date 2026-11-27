package com.capstone.parity.api;
public record ContainerRiskRequest(
    String applicationName,
    String containerYaml
) {}
