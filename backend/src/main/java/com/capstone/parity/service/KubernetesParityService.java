
package com.capstone.parity.service;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import org.springframework.stereotype.Service;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;

import com.capstone.parity.api.KubernetesParityRequest;
import com.capstone.parity.api.KubernetesParityResponse;
import com.capstone.parity.api.KubernetesParityResponse.ParityFinding;

@Service
public class KubernetesParityService {

    private static final int MAX_YAML_CHARS = 1_000_000;

    public KubernetesParityResponse analyze(
            KubernetesParityRequest request) {

        validateRequest(request);

        Map<String, Map<String, Object>> source =
                parseResources(request.sourceYaml());

        Map<String, Map<String, Object>> target =
                parseResources(request.targetYaml());

        List<ParityFinding> findings = new ArrayList<>();

        Set<String> identities = new TreeSet<>();
        identities.addAll(source.keySet());
        identities.addAll(target.keySet());

        int resourcesCompared = 0;

        for (String identity : identities) {
            Map<String, Object> sourceResource = source.get(identity);
            Map<String, Object> targetResource = target.get(identity);

            if (sourceResource == null) {
                findings.add(finding(
                        "RESOURCE_SOURCE_ONLY",
                        identity,
                        "metadata",
                        "UNEXPECTED_RESOURCE",
                        "MEDIUM",
                        10,
                        "Resource exists only in the target environment.",
                        "Verify whether the target-only resource is intentional."
                ));
                continue;
            }

            if (targetResource == null) {
                findings.add(finding(
                        "RESOURCE_MISSING_TARGET",
                        identity,
                        "metadata",
                        "MISSING_RESOURCE",
                        "HIGH",
                        30,
                        "Resource exists in source but is missing in target.",
                        "Confirm whether the resource must be included in the target deployment."
                ));
                continue;
            }

            resourcesCompared++;

            String kind = stringValue(sourceResource.get("kind"));

            if (isWorkload(kind)) {
                compareWorkload(
                        identity, sourceResource, targetResource, findings);
            }

            if ("Service".equals(kind)) {
                compareService(
                        identity, sourceResource, targetResource, findings);
            }

            if ("ConfigMap".equals(kind)) {
                compareConfigMap(
                        identity, sourceResource, targetResource, findings);
            }
        }

        findings.sort(
                Comparator.comparing(ParityFinding::severity)
                        .thenComparing(ParityFinding::resource)
                        .thenComparing(ParityFinding::path)
        );

        int riskScore = Math.min(
                100,
                findings.stream()
                        .mapToInt(ParityFinding::riskWeight)
                        .sum()
        );

        String riskLevel = riskScore >= 60 ? "HIGH"
                : riskScore >= 30 ? "MEDIUM"
                : riskScore > 0 ? "LOW"
                : "NONE";

        return new KubernetesParityResponse(
                request.applicationName().trim(),
                request.sourceEnvironment().trim(),
                request.targetEnvironment().trim(),
                findings.isEmpty(),
                riskScore,
                riskLevel,
                resourcesCompared,
                List.copyOf(findings),
                "Deterministic heuristic score, not a probability of deployment failure. "
                + "This comparison does not validate against a live Kubernetes cluster."
        );
    }

    private void validateRequest(KubernetesParityRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("Request body is required.");
        }

        requireText(request.applicationName(), "applicationName");
        requireText(request.sourceEnvironment(), "sourceEnvironment");
        requireText(request.targetEnvironment(), "targetEnvironment");
        requireText(request.sourceYaml(), "sourceYaml");
        requireText(request.targetYaml(), "targetYaml");

        if (request.sourceYaml().length() > MAX_YAML_CHARS
                || request.targetYaml().length() > MAX_YAML_CHARS) {
            throw new IllegalArgumentException(
                    "Each YAML input must be at most 1,000,000 characters.");
        }

        if (request.sourceEnvironment().trim()
                .equalsIgnoreCase(request.targetEnvironment().trim())) {
            throw new IllegalArgumentException(
                    "Source and target environments must be different.");
        }
    }

    private void requireText(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(
                    field + " must not be empty.");
        }
    }

    private Map<String, Map<String, Object>> parseResources(String yamlText) {
        LoaderOptions options = new LoaderOptions();
        options.setAllowDuplicateKeys(false);
        options.setMaxAliasesForCollections(20);
        options.setCodePointLimit(MAX_YAML_CHARS);

        Yaml yaml = new Yaml(new SafeConstructor(options));

        Map<String, Map<String, Object>> resources =
                new LinkedHashMap<>();

        try {
            for (Object document : yaml.loadAll(yamlText)) {
                if (document == null) {
                    continue;
                }

                Map<String, Object> resource = asMap(document);
                String apiVersion = requiredString(
                        resource.get("apiVersion"), "apiVersion");
                String kind = requiredString(
                        resource.get("kind"), "kind");

                Map<String, Object> metadata =
                        asMap(resource.get("metadata"));

                String name = requiredString(
                        metadata.get("name"), "metadata.name");

                String namespace = stringValue(metadata.get("namespace"));
                if (namespace.isBlank()) {
                    namespace = "default";
                }

                String identity = apiVersion + "|"
                        + kind + "|" + namespace + "|" + name;

                if (resources.putIfAbsent(identity, resource) != null) {
                    throw new IllegalArgumentException(
                            "Duplicate Kubernetes resource identity: "
                                    + identity);
                }
            }
        } catch (IllegalArgumentException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new IllegalArgumentException(
                    "Invalid Kubernetes YAML: "
                            + ex.getMessage(), ex);
        }

        if (resources.isEmpty()) {
            throw new IllegalArgumentException(
                    "YAML must contain at least one Kubernetes resource.");
        }

        return resources;
    }

    private void compareWorkload(
            String identity,
            Map<String, Object> source,
            Map<String, Object> target,
            List<ParityFinding> findings) {

        Map<String, Object> sourceSpec = asMap(source.get("spec"));
        Map<String, Object> targetSpec = asMap(target.get("spec"));

        // Replica counts can intentionally differ across environments.
        compareOptionalValue(
                identity, "spec.replicas",
                sourceSpec.get("replicas"),
                targetSpec.get("replicas"),
                "REPLICA_COUNT_DIFFERENCE", "LOW", 5,
                "Replica counts differ between environments.",
                "Confirm that the target replica count meets its availability requirements.",
                findings);

        Map<String, Object> sourceTemplate =
                asMap(sourceSpec.get("template"));
        Map<String, Object> targetTemplate =
                asMap(targetSpec.get("template"));

        Map<String, Object> sourcePodSpec =
                asMap(sourceTemplate.get("spec"));
        Map<String, Object> targetPodSpec =
                asMap(targetTemplate.get("spec"));

        compareContainers(
                identity,
                asList(sourcePodSpec.get("containers")),
                asList(targetPodSpec.get("containers")),
                findings);
    }

    private void compareContainers(
            String identity,
            List<Object> sourceContainers,
            List<Object> targetContainers,
            List<ParityFinding> findings) {

        Map<String, Map<String, Object>> sourceByName =
                containersByName(sourceContainers);
        Map<String, Map<String, Object>> targetByName =
                containersByName(targetContainers);

        Set<String> names = new TreeSet<>();
        names.addAll(sourceByName.keySet());
        names.addAll(targetByName.keySet());

        for (String name : names) {
            String path = "spec.template.spec.containers[" + name + "]";

            Map<String, Object> source = sourceByName.get(name);
            Map<String, Object> target = targetByName.get(name);

            if (source == null || target == null) {
                findings.add(finding(
                        "CONTAINER_SET_DIFFERENCE",
                        identity,
                        path,
                        "CONTAINER_DIFFERENCE",
                        "HIGH",
                        25,
                        "A named container is missing from one environment.",
                        "Confirm that the target has the required container."
                ));
                continue;
            }

            compareOptionalValue(
                    identity, path + ".image",
                    source.get("image"), target.get("image"),
                    "IMAGE_MISMATCH", "HIGH", 25,
                    "Container image references differ.",
                    "Verify the intended image version or immutable digest.",
                    findings);

            compareEnv(
                    identity, path + ".env",
                    asList(source.get("env")),
                    asList(target.get("env")),
                    findings);

            comparePresence(
                    identity, path + ".readinessProbe",
                    source.get("readinessProbe"),
                    target.get("readinessProbe"),
                    "PROBE_DIFFERENCE",
                    "Readiness probe configuration differs.",
                    findings);

            comparePresence(
                    identity, path + ".livenessProbe",
                    source.get("livenessProbe"),
                    target.get("livenessProbe"),
                    "PROBE_DIFFERENCE",
                    "Liveness probe configuration differs.",
                    findings);

            comparePresence(
                    identity, path + ".startupProbe",
                    source.get("startupProbe"),
                    target.get("startupProbe"),
                    "PROBE_DIFFERENCE",
                    "Startup probe configuration differs.",
                    findings);

            compareResourceRequirements(
                    identity, path + ".resources",
                    asMap(source.get("resources")),
                    asMap(target.get("resources")),
                    findings);
        }
    }

    private void compareEnv(
            String identity,
            String path,
            List<Object> sourceEnv,
            List<Object> targetEnv,
            List<ParityFinding> findings) {

        Map<String, Map<String, Object>> sourceByName =
                namedEntries(sourceEnv);
        Map<String, Map<String, Object>> targetByName =
                namedEntries(targetEnv);

        Set<String> names = new TreeSet<>();
        names.addAll(sourceByName.keySet());
        names.addAll(targetByName.keySet());

        for (String name : names) {
            Map<String, Object> source = sourceByName.get(name);
            Map<String, Object> target = targetByName.get(name);

            if (source == null || target == null) {
                findings.add(finding(
                        "ENVIRONMENT_VARIABLE_SET_DIFFERENCE",
                        identity,
                        path + "[" + name + "]",
                        "ENVIRONMENT_DIFFERENCE",
                        "HIGH",
                        20,
                        "An environment-variable definition exists in only one environment.",
                        "Verify the required variable and its source without exposing its value."
                ));
                continue;
            }

            // Compare definitions, but never include actual values in findings.
            boolean sourceHasValue = source.containsKey("value");
            boolean targetHasValue = target.containsKey("value");

            Object sourceRef = source.get("valueFrom");
            Object targetRef = target.get("valueFrom");

            if (sourceHasValue != targetHasValue
                    || !safeReference(sourceRef).equals(safeReference(targetRef))
                    || sourceRef != null && targetRef != null
                        && !safeReference(sourceRef).equals(safeReference(targetRef))) {

                findings.add(finding(
                        "ENVIRONMENT_VARIABLE_SOURCE_DIFFERENCE",
                        identity,
                        path + "[" + name + "]",
                        "ENVIRONMENT_SOURCE_MISMATCH",
                        "HIGH",
                        20,
                        "The environment-variable source differs between environments.",
                        "Verify the variable definition or Secret/ConfigMap reference. Values are intentionally omitted."
                ));
            } else if (sourceHasValue && targetHasValue
                    && !java.util.Objects.equals(
                            source.get("value"), target.get("value"))) {
                findings.add(finding(
                        "ENVIRONMENT_VARIABLE_VALUE_DIFFERENCE",
                        identity,
                        path + "[" + name + "]",
                        "ENVIRONMENT_VALUE_MISMATCH",
                        "MEDIUM",
                        10,
                        "The environment-variable values differ; values are redacted.",
                        "Confirm whether the difference is expected for the target environment."
                ));
            }
        }
    }

    private void compareResourceRequirements(
            String identity,
            String path,
            Map<String, Object> source,
            Map<String, Object> target,
            List<ParityFinding> findings) {

        for (String category : List.of("requests", "limits")) {
            Map<String, Object> sourceValues = asMap(source.get(category));
            Map<String, Object> targetValues = asMap(target.get(category));

            for (String resource : List.of("cpu", "memory")) {
                Object expected = sourceValues.get(resource);
                Object actual = targetValues.get(resource);

                if (expected == null && actual == null) {
                    continue;
                }

                if (expected == null || actual == null) {
                    findings.add(finding(
                            "RESOURCE_REQUIREMENT_DIFFERENCE",
                            identity,
                            path + "." + category + "." + resource,
                            "RESOURCE_REQUIREMENT_DIFFERENCE",
                            "MEDIUM",
                            10,
                            "CPU or memory " + category
                                    + " is defined in only one environment.",
                            "Confirm the target resource policy and capacity requirements."
                    ));
                } else if (!expected.toString().equals(actual.toString())) {
                    findings.add(finding(
                            "RESOURCE_REQUIREMENT_MISMATCH",
                            identity,
                            path + "." + category + "." + resource,
                            "RESOURCE_REQUIREMENT_MISMATCH",
                            "MEDIUM",
                            10,
                            "CPU or memory " + category + " differs.",
                            "Verify that the target allocation meets workload requirements."
                    ));
                }
            }
        }
    }

    private void compareService(
            String identity,
            Map<String, Object> source,
            Map<String, Object> target,
            List<ParityFinding> findings) {

        Map<String, Object> sourceSpec = asMap(source.get("spec"));
        Map<String, Object> targetSpec = asMap(target.get("spec"));

        compareOptionalValue(
                identity, "spec.type",
                sourceSpec.get("type"), targetSpec.get("type"),
                "SERVICE_TYPE_MISMATCH", "MEDIUM", 10,
                "Service types differ.",
                "Verify whether the target should use the same exposure model.",
                findings);

        compareOptionalValue(
                identity, "spec.ports",
                normalizedPorts(sourceSpec.get("ports")),
                normalizedPorts(targetSpec.get("ports")),
                "SERVICE_PORT_MISMATCH", "HIGH", 20,
                "Service ports or target ports differ.",
                "Verify the target port mapping and application listener.",
                findings);

        compareOptionalValue(
                identity, "spec.selector",
                sourceSpec.get("selector"), targetSpec.get("selector"),
                "SERVICE_SELECTOR_MISMATCH", "HIGH", 20,
                "Service selectors differ.",
                "Verify that the target Service selects the intended Pods.",
                findings);
    }

    private void compareConfigMap(
            String identity,
            Map<String, Object> source,
            Map<String, Object> target,
            List<ParityFinding> findings) {

        Map<String, Object> sourceData = asMap(source.get("data"));
        Map<String, Object> targetData = asMap(target.get("data"));

        Set<String> keys = new TreeSet<>();
        keys.addAll(sourceData.keySet());
        keys.addAll(targetData.keySet());

        for (String key : keys) {
            boolean inSource = sourceData.containsKey(key);
            boolean inTarget = targetData.containsKey(key);

            if (!inSource || !inTarget) {
                findings.add(finding(
                        "CONFIGMAP_KEY_DIFFERENCE",
                        identity,
                        "data." + key,
                        "CONFIGURATION_KEY_DIFFERENCE",
                        "MEDIUM",
                        10,
                        "A ConfigMap key exists in only one environment.",
                        "Verify whether the configuration key is required in the target."
                ));
            } else if (!java.util.Objects.equals(
                    sourceData.get(key), targetData.get(key))) {
                findings.add(finding(
                        "CONFIGMAP_VALUE_DIFFERENCE",
                        identity,
                        "data." + key,
                        "CONFIGURATION_VALUE_MISMATCH",
                        "MEDIUM",
                        10,
                        "ConfigMap values differ; values are omitted from the report.",
                        "Confirm whether the target-specific value is intentional."
                ));
            }
        }
    }

    private void comparePresence(
            String identity,
            String path,
            Object source,
            Object target,
            String ruleId,
            String message,
            List<ParityFinding> findings) {

        if ((source == null) != (target == null)) {
            findings.add(finding(
                    ruleId,
                    identity,
                    path,
                    "PRESENCE_MISMATCH",
                    "MEDIUM",
                    10,
                    message,
                    "Review the target workload's health-check configuration."
            ));
        }
    }

    private void compareOptionalValue(
            String identity,
            String path,
            Object source,
            Object target,
            String ruleId,
            String severity,
            int weight,
            String message,
            String recommendation,
            List<ParityFinding> findings) {

        if (!java.util.Objects.equals(source, target)) {
            findings.add(finding(
                    ruleId, identity, path, "MISMATCH",
                    severity, weight, message, recommendation));
        }
    }

    private ParityFinding finding(
            String ruleId,
            String resource,
            String path,
            String type,
            String severity,
            int riskWeight,
            String message,
            String recommendation) {

        return new ParityFinding(
                ruleId, resource, path, type, severity,
                riskWeight, message, recommendation);
    }

    private boolean isWorkload(String kind) {
        return Set.of(
                "Deployment", "StatefulSet", "DaemonSet")
                .contains(kind);
    }

    private Map<String, Map<String, Object>> containersByName(
            List<Object> containers) {

        Map<String, Map<String, Object>> result = new HashMap<>();

        for (Object item : containers) {
            Map<String, Object> container = asMap(item);
            String name = stringValue(container.get("name"));

            if (!name.isBlank()) {
                result.put(name, container);
            }
        }

        return result;
    }

    private Map<String, Map<String, Object>> namedEntries(
            List<Object> entries) {

        Map<String, Map<String, Object>> result = new HashMap<>();

        for (Object item : entries) {
            Map<String, Object> entry = asMap(item);
            String name = stringValue(entry.get("name"));

            if (!name.isBlank()) {
                result.put(name, entry);
            }
        }

        return result;
    }

    private List<Object> normalizedPorts(Object ports) {
        List<Object> result = new ArrayList<>();

        for (Object item : asList(ports)) {
            Map<String, Object> port = asMap(item);

            Map<String, Object> normalized = new LinkedHashMap<>();
            for (String key : List.of(
                    "name", "port", "targetPort", "protocol", "nodePort")) {
                if (port.containsKey(key)) {
                    normalized.put(key, port.get(key));
                }
            }
            result.add(normalized);
        }

        result.sort(Comparator.comparing(Object::toString));
        return result;
    }

    private String safeReference(Object value) {
        if (value == null) {
            return "";
        }

        Map<String, Object> reference = asMap(value);
        return new java.util.TreeMap<>(reference).toString();
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> asMap(Object value) {
        if (!(value instanceof Map<?, ?> map)) {
            return new LinkedHashMap<>();
        }

        Map<String, Object> result = new LinkedHashMap<>();
        for (Map.Entry<?, ?> entry : map.entrySet()) {
            if (entry.getKey() instanceof String key) {
                result.put(key, entry.getValue());
            }
        }
        return result;
    }

    private List<Object> asList(Object value) {
        if (!(value instanceof Collection<?> collection)) {
            return List.of();
        }
        return new ArrayList<>(collection);
    }

    private String requiredString(Object value, String field) {
        String text = stringValue(value);
        if (text.isBlank()) {
            throw new IllegalArgumentException(
                    "Every resource must define " + field + ".");
        }
        return text;
    }

    private String stringValue(Object value) {
        return value == null ? "" : value.toString().trim();
    }
}
