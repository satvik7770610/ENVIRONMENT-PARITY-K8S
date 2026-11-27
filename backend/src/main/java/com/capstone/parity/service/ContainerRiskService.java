package com.capstone.parity.service;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;

import com.capstone.parity.api.ContainerRiskRequest;
import com.capstone.parity.api.ContainerRiskResponse;
import com.capstone.parity.api.ContainerRiskResponse.ContainerSummary;
import com.capstone.parity.api.ContainerRiskResponse.RiskFinding;

@Service
public class ContainerRiskService {
    private static final int MAX_YAML_CHARS = 1_000_000;

    public ContainerRiskResponse analyze(ContainerRiskRequest request) {
        if (request == null || blank(request.applicationName()) || blank(request.containerYaml())) {
            throw new IllegalArgumentException("Application name and container YAML are required.");
        }
        if (request.containerYaml().length() > MAX_YAML_CHARS) {
            throw new IllegalArgumentException("Container YAML must be at most 1,000,000 characters.");
        }

        LoaderOptions options = new LoaderOptions();
        options.setAllowDuplicateKeys(false);
        options.setMaxAliasesForCollections(20);
        options.setCodePointLimit(MAX_YAML_CHARS);
        Yaml yaml = new Yaml(new SafeConstructor(options));
        List<Map<String, Object>> containers = new ArrayList<>();
        List<Map<String, Object>> containerPodSpecs = new ArrayList<>();

        try {
            for (Object document : yaml.loadAll(request.containerYaml())) {
                Map<String, Object> resource = asMap(document);
                if (resource.isEmpty()) continue;
                Map<String, Object> spec = asMap(resource.get("spec"));
                String kind = text(resource.get("kind"));
                Map<String, Object> podSpec = switch (kind) {
                    case "Pod" -> spec;
                    case "Deployment", "StatefulSet", "DaemonSet", "ReplicaSet", "Job" ->
                            asMap(asMap(spec.get("template")).get("spec"));
                    case "CronJob" -> asMap(asMap(asMap(asMap(spec.get("jobTemplate")).get("spec")).get("template")).get("spec"));
                    default -> new LinkedHashMap<>();
                };
                if (podSpec.isEmpty() && !"Pod".equals(kind)) continue;
                for (Object item : asList(podSpec.get("containers"))) {
                    Map<String, Object> container = asMap(item);
                    if (!container.isEmpty()) {
                        containers.add(container);
                        containerPodSpecs.add(podSpec);
                    }
                }
            }
        } catch (IllegalArgumentException exception) {
            throw exception;
        } catch (Exception exception) {
            throw new IllegalArgumentException("Invalid Kubernetes YAML: " + exception.getMessage());
        }

        if (containers.isEmpty()) {
            throw new IllegalArgumentException("YAML must contain a Pod or workload with at least one container.");
        }

        List<RiskFinding> findings = new ArrayList<>();
        for (int i = 0; i < containers.size(); i++) {
            inspectContainer(containers.get(i), containerPodSpecs.get(i), findings);
        }
        int score = Math.min(100, findings.stream().mapToInt(RiskFinding::riskWeight).sum());
        String level = score >= 60 ? "HIGH" : score >= 30 ? "MEDIUM" : score > 0 ? "LOW" : "NONE";

        Map<String, Object> first = containers.get(0);
        Map<String, Object> firstPod = containerPodSpecs.get(0);
        Map<String, Object> resources = asMap(first.get("resources"));
        Map<String, Object> containerSecurity = asMap(first.get("securityContext"));
        Map<String, Object> podSecurity = asMap(firstPod.get("securityContext"));
        boolean runAsNonRoot = Boolean.TRUE.equals(firstPod.get("runAsNonRoot"))
                || Boolean.TRUE.equals(containerSecurity.get("runAsNonRoot"))
                || Boolean.TRUE.equals(podSecurity.get("runAsNonRoot"));
        boolean readOnly = Boolean.TRUE.equals(containerSecurity.get("readOnlyRootFilesystem"));
        boolean privileged = Boolean.TRUE.equals(containerSecurity.get("privileged"));
        int portCount = asList(first.get("ports")).size();
        ContainerSummary summary = new ContainerSummary(
                text(first.get("image")), !asMap(resources.get("limits")).isEmpty(),
                !asMap(resources.get("requests")).isEmpty(),
                !asMap(first.get("readinessProbe")).isEmpty(),
                !asMap(first.get("livenessProbe")).isEmpty(),
                !containerSecurity.isEmpty() || !podSecurity.isEmpty(), runAsNonRoot,
                readOnly, privileged, portCount);

        return new ContainerRiskResponse(request.applicationName().trim(), score, level,
                List.copyOf(findings), summary,
                "Static Kubernetes manifest checks only. This does not read live container metrics or inspect a running cluster.");
    }

    private void inspectContainer(Map<String, Object> container, Map<String, Object> podSpec,
            List<RiskFinding> findings) {
        String name = text(container.get("name"));
        if (name.isBlank()) name = "unnamed container";
        String prefix = name + ": ";
        String image = text(container.get("image"));
        if (image.isBlank()) {
            add(findings, "IMAGE_MISSING", "Image", "HIGH", 25,
                    prefix + "no image is configured.", "Set an explicit image and pin it to an immutable digest.");
        } else if (image.endsWith(":latest") || (!image.contains("@sha256:") && !hasVersionTag(image))) {
            add(findings, "IMAGE_NOT_PINNED", "Image", "MEDIUM", 15,
                    prefix + "image is not pinned to an immutable digest or version tag.",
                    "Pin the image to a reviewed version or sha256 digest for repeatable deployments.");
        }

        Map<String, Object> resources = asMap(container.get("resources"));
        if (asMap(resources.get("limits")).isEmpty()) {
            add(findings, "RESOURCE_LIMITS_MISSING", "Resources", "MEDIUM", 15,
                    prefix + "CPU and memory limits are not configured.",
                    "Set CPU and memory limits to reduce noisy-neighbor and resource-exhaustion risk.");
        }
        if (asMap(resources.get("requests")).isEmpty()) {
            add(findings, "RESOURCE_REQUESTS_MISSING", "Resources", "LOW", 8,
                    prefix + "CPU and memory requests are not configured.",
                    "Set resource requests so the scheduler can place this workload reliably.");
        }
        if (asMap(container.get("readinessProbe")).isEmpty()) {
            add(findings, "READINESS_PROBE_MISSING", "Health checks", "MEDIUM", 10,
                    prefix + "has no readiness probe.", "Add a readiness probe so traffic is sent only to ready containers.");
        }
        if (asMap(container.get("livenessProbe")).isEmpty()) {
            add(findings, "LIVENESS_PROBE_MISSING", "Health checks", "LOW", 7,
                    prefix + "has no liveness probe.", "Add a liveness probe if Kubernetes should restart an unhealthy process.");
        }

        Map<String, Object> security = asMap(container.get("securityContext"));
        Map<String, Object> podSecurity = asMap(podSpec.get("securityContext"));
        boolean runAsNonRoot = Boolean.TRUE.equals(security.get("runAsNonRoot"))
                || Boolean.TRUE.equals(podSecurity.get("runAsNonRoot"));
        if (!runAsNonRoot) {
            add(findings, "RUN_AS_NON_ROOT_MISSING", "Security", "HIGH", 20,
                    prefix + "is not configured to run as a non-root user.",
                    "Set runAsNonRoot: true and configure a non-zero runAsUser where the image supports it.");
        }
        if (!Boolean.TRUE.equals(security.get("readOnlyRootFilesystem"))) {
            add(findings, "ROOT_FILESYSTEM_WRITABLE", "Security", "MEDIUM", 10,
                    prefix + "root filesystem is not configured as read-only.",
                    "Set readOnlyRootFilesystem: true and mount writable paths explicitly where needed.");
        }
        if (Boolean.TRUE.equals(security.get("privileged"))) {
            add(findings, "PRIVILEGED_CONTAINER", "Security", "HIGH", 30,
                    prefix + "runs in privileged mode.", "Remove privileged mode and grant only the capabilities this container requires.");
        }
        if (security.isEmpty() && podSecurity.isEmpty()) {
            add(findings, "SECURITY_CONTEXT_MISSING", "Security", "MEDIUM", 10,
                    prefix + "has no security context.",
                    "Add a restrictive security context, including dropped capabilities and seccomp settings.");
        }
    }

    private boolean hasVersionTag(String image) {
        int slash = image.lastIndexOf('/');
        int colon = image.lastIndexOf(':');
        return colon > slash;
    }

    private void add(List<RiskFinding> findings, String rule, String category, String severity,
            int weight, String message, String recommendation) {
        findings.add(new RiskFinding(rule, category, severity, weight, message, recommendation));
    }

    private boolean blank(String value) { return value == null || value.isBlank(); }
    private String text(Object value) { return value == null ? "" : value.toString().trim(); }

    private Map<String, Object> asMap(Object value) {
        if (!(value instanceof Map<?, ?> input)) return new LinkedHashMap<>();
        Map<String, Object> result = new LinkedHashMap<>();
        input.forEach((key, item) -> { if (key instanceof String name) result.put(name, item); });
        return result;
    }

    private List<Object> asList(Object value) {
        if (!(value instanceof Collection<?> collection)) return List.of();
        return new ArrayList<>(collection);
    }
}
