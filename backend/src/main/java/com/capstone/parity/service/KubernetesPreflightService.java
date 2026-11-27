package com.capstone.parity.service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import org.springframework.stereotype.Service;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;

import com.capstone.parity.api.KubernetesPreflightRequest;
import com.capstone.parity.api.KubernetesPreflightResponse;
import com.capstone.parity.api.KubernetesPreflightResponse.Finding;

@Service
public class KubernetesPreflightService {
    private static final int MAX_YAML_CHARS = 1_000_000;
    private static final int MAX_RESOURCES = 500;

    public KubernetesPreflightResponse analyze(KubernetesPreflightRequest request) {
        validate(request);
        Map<ResourceKey, Map<String, Object>> resources = parse(request.manifestYaml());
        List<Finding> findings = new ArrayList<>();

        for (Map.Entry<ResourceKey, Map<String, Object>> entry : resources.entrySet()) {
            ResourceKey key = entry.getKey();
            Map<String, Object> resource = entry.getValue();
            switch (key.kind()) {
                case "Service" -> checkServiceSelector(key, resource, resources, findings);
                case "Ingress" -> checkIngress(key, resource, resources, findings);
                case "HorizontalPodAutoscaler" -> checkAutoscaler(key, resource, resources, findings);
                default -> { }
            }
            if (isWorkload(key.kind())) checkWorkloadReferences(key, resource, resources, findings);
        }

        findings.sort(Comparator.comparing(Finding::severity)
                .thenComparing(Finding::resource).thenComparing(Finding::path));
        int score = Math.min(100, findings.stream().mapToInt(finding ->
                "HIGH".equals(finding.severity()) ? 25 : "MEDIUM".equals(finding.severity()) ? 15 : 8).sum());
        String readiness = findings.isEmpty() ? "READY"
                : findings.stream().anyMatch(finding -> "HIGH".equals(finding.severity())) ? "BLOCKED" : "REVIEW";

        return new KubernetesPreflightResponse(request.applicationName().trim(), request.environment().trim(),
                resources.size(), readiness, score, List.copyOf(findings),
                "Static manifest reference checks only. This does not contact a cluster or validate Kubernetes API schemas and admission policies.");
    }

    private void validate(KubernetesPreflightRequest request) {
        if (request == null || blank(request.applicationName()) || blank(request.environment())
                || blank(request.manifestYaml())) {
            throw new IllegalArgumentException("Application name, environment, and Kubernetes YAML are required.");
        }
        if (request.applicationName().trim().length() > 160 || request.environment().trim().length() > 80) {
            throw new IllegalArgumentException("Application name must be at most 160 characters and environment at most 80 characters.");
        }
        if (request.manifestYaml().length() > MAX_YAML_CHARS) {
            throw new IllegalArgumentException("Manifest YAML must be at most 1,000,000 characters.");
        }
    }

    private Map<ResourceKey, Map<String, Object>> parse(String yamlText) {
        LoaderOptions options = new LoaderOptions();
        options.setAllowDuplicateKeys(false);
        options.setMaxAliasesForCollections(20);
        options.setCodePointLimit(MAX_YAML_CHARS);
        Yaml yaml = new Yaml(new SafeConstructor(options));
        Map<ResourceKey, Map<String, Object>> resources = new TreeMap<>(Comparator
                .comparing(ResourceKey::kind).thenComparing(ResourceKey::namespace).thenComparing(ResourceKey::name));
        try {
            for (Object document : yaml.loadAll(yamlText)) {
                if (document == null) continue;
                Map<String, Object> resource = asMap(document);
                if (resource.isEmpty()) throw new IllegalArgumentException("Each YAML document must be a Kubernetes resource object.");
                String apiVersion = text(resource.get("apiVersion"));
                String kind = text(resource.get("kind"));
                Map<String, Object> metadata = asMap(resource.get("metadata"));
                String name = text(metadata.get("name"));
                if (apiVersion.isBlank() || kind.isBlank() || name.isBlank()) {
                    throw new IllegalArgumentException("Every resource needs apiVersion, kind, and metadata.name.");
                }
                String namespace = "Namespace".equals(kind) ? "" : text(metadata.get("namespace"));
                if (namespace.isBlank() && !"Namespace".equals(kind)) namespace = "default";
                ResourceKey key = new ResourceKey(kind, namespace, name);
                if (resources.putIfAbsent(key, resource) != null) {
                    throw new IllegalArgumentException("Duplicate resource in manifest bundle: " + key.label() + ".");
                }
                if (resources.size() > MAX_RESOURCES) {
                    throw new IllegalArgumentException("Manifest bundle can contain at most 500 resources.");
                }
            }
        } catch (IllegalArgumentException exception) {
            throw exception;
        } catch (Exception exception) {
            throw new IllegalArgumentException("Invalid Kubernetes YAML: " + exception.getMessage());
        }
        if (resources.isEmpty()) throw new IllegalArgumentException("Add at least one Kubernetes resource to analyze.");
        return resources;
    }

    private void checkServiceSelector(ResourceKey serviceKey, Map<String, Object> service,
            Map<ResourceKey, Map<String, Object>> resources, List<Finding> findings) {
        Map<String, Object> selector = asMap(asMap(service.get("spec")).get("selector"));
        if (selector.isEmpty()) return; // Selectorless Services can be intentional.
        boolean matched = resources.entrySet().stream().anyMatch(entry ->
                isPodResource(entry.getKey().kind())
                        && entry.getKey().namespace().equals(serviceKey.namespace())
                        && selectorMatches(selector, podLabels(entry.getKey().kind(), entry.getValue())));
        if (!matched) add(findings, "SERVICE_SELECTOR_NO_MATCH", "HIGH", serviceKey,
                "spec.selector", "No Pod or workload in this namespace has labels matching the Service selector.",
                "Align the Service selector with the labels on a Pod template, or add the intended workload to this manifest bundle.");
    }

    private void checkIngress(ResourceKey ingressKey, Map<String, Object> ingress,
            Map<ResourceKey, Map<String, Object>> resources, List<Finding> findings) {
        Map<String, Object> spec = asMap(ingress.get("spec"));
        checkIngressBackend(ingressKey, asMap(spec.get("defaultBackend")), "spec.defaultBackend", resources, findings);
        List<Object> rules = asList(spec.get("rules"));
        for (int r = 0; r < rules.size(); r++) {
            Map<String, Object> http = asMap(asMap(rules.get(r)).get("http"));
            List<Object> paths = asList(http.get("paths"));
            for (int p = 0; p < paths.size(); p++) {
                Map<String, Object> path = asMap(paths.get(p));
                Map<String, Object> backend = asMap(path.get("backend"));
                if (backend.containsKey("service")) {
                    checkIngressBackend(ingressKey, backend, "spec.rules[" + r + "].http.paths[" + p + "].backend", resources, findings);
                } else if (backend.containsKey("serviceName")) {
                    checkReference(findings, "INGRESS_SERVICE_MISSING", "HIGH", ingressKey,
                            "spec.rules[" + r + "].http.paths[" + p + "].backend.serviceName",
                            new ResourceKey("Service", ingressKey.namespace(), text(backend.get("serviceName"))), resources,
                            "Ingress backend Service was not found in this namespace.", "Create the Service or correct the Ingress backend name.", false);
                }
            }
        }
    }

    private void checkIngressBackend(ResourceKey ingressKey, Map<String, Object> backend, String path,
            Map<ResourceKey, Map<String, Object>> resources, List<Finding> findings) {
        Map<String, Object> service = asMap(backend.get("service"));
        String name = text(service.get("name"));
        if (!name.isBlank()) checkReference(findings, "INGRESS_SERVICE_MISSING", "HIGH", ingressKey,
                path + ".service.name", new ResourceKey("Service", ingressKey.namespace(), name), resources,
                "Ingress backend Service was not found in this namespace.", "Create the Service or correct the Ingress backend name.", false);
    }

    private void checkAutoscaler(ResourceKey autoscalerKey, Map<String, Object> autoscaler,
            Map<ResourceKey, Map<String, Object>> resources, List<Finding> findings) {
        Map<String, Object> target = asMap(asMap(autoscaler.get("spec")).get("scaleTargetRef"));
        String kind = text(target.get("kind"));
        String name = text(target.get("name"));
        if (kind.isBlank() || name.isBlank()) return;
        checkReference(findings, "HPA_TARGET_MISSING", "HIGH", autoscalerKey, "spec.scaleTargetRef",
                new ResourceKey(kind, autoscalerKey.namespace(), name), resources,
                "HorizontalPodAutoscaler target was not found in this namespace.",
                "Add the target workload or correct scaleTargetRef.kind and name.", false);
    }

    private void checkWorkloadReferences(ResourceKey workloadKey, Map<String, Object> workload,
            Map<ResourceKey, Map<String, Object>> resources, List<Finding> findings) {
        Map<String, Object> podSpec = podSpec(workloadKey.kind(), workload);
        if (podSpec.isEmpty()) return;
        String prefix = workloadKey.kind().equals("Pod") ? "spec" : "spec.template.spec";

        String serviceAccount = text(podSpec.get("serviceAccountName"));
        if (!serviceAccount.isBlank() && !"default".equals(serviceAccount)) {
            reference(findings, "SERVICE_ACCOUNT_MISSING", "MEDIUM", workloadKey, prefix + ".serviceAccountName",
                    "ServiceAccount was not found in this namespace.", "Add the ServiceAccount or use an existing account.",
                    "ServiceAccount", serviceAccount, workloadKey.namespace(), resources, false);
        }
        List<Object> imagePullSecrets = asList(podSpec.get("imagePullSecrets"));
        for (int i = 0; i < imagePullSecrets.size(); i++) {
            reference(findings, "IMAGE_PULL_SECRET_MISSING", "HIGH", workloadKey,
                    prefix + ".imagePullSecrets[" + i + "].name", "Image pull Secret was not found in this namespace.",
                    "Create the registry Secret in the workload namespace or correct its name.", "Secret",
                    text(asMap(imagePullSecrets.get(i)).get("name")), workloadKey.namespace(), resources, false);
        }

        List<Object> volumes = asList(podSpec.get("volumes"));
        for (int i = 0; i < volumes.size(); i++) {
            Map<String, Object> volume = asMap(volumes.get(i));
            String path = prefix + ".volumes[" + i + "]";
            Map<String, Object> configMap = asMap(volume.get("configMap"));
            reference(findings, "CONFIGMAP_MISSING", "HIGH", workloadKey, path + ".configMap.name",
                    "Referenced ConfigMap was not found in this namespace.", "Add the ConfigMap to this bundle or correct the volume reference.",
                    "ConfigMap", text(configMap.get("name")), workloadKey.namespace(), resources, Boolean.TRUE.equals(configMap.get("optional")));
            Map<String, Object> secret = asMap(volume.get("secret"));
            reference(findings, "SECRET_MISSING", "HIGH", workloadKey, path + ".secret.secretName",
                    "Referenced Secret was not found in this namespace.", "Add the Secret to this bundle or correct the volume reference.",
                    "Secret", text(secret.get("secretName")), workloadKey.namespace(), resources, Boolean.TRUE.equals(secret.get("optional")));
            Map<String, Object> pvc = asMap(volume.get("persistentVolumeClaim"));
            reference(findings, "PVC_MISSING", "HIGH", workloadKey, path + ".persistentVolumeClaim.claimName",
                    "PersistentVolumeClaim was not found in this namespace.", "Add the PVC to this bundle or correct the claim name.",
                    "PersistentVolumeClaim", text(pvc.get("claimName")), workloadKey.namespace(), resources, false);
            Map<String, Object> projected = asMap(volume.get("projected"));
            List<Object> sources = asList(projected.get("sources"));
            for (int s = 0; s < sources.size(); s++) {
                Map<String, Object> source = asMap(sources.get(s));
                Map<String, Object> projectedConfig = asMap(source.get("configMap"));
                reference(findings, "CONFIGMAP_MISSING", "HIGH", workloadKey, path + ".projected.sources[" + s + "].configMap.name",
                        "Projected ConfigMap was not found in this namespace.", "Add the ConfigMap or correct the volume reference.",
                        "ConfigMap", text(projectedConfig.get("name")), workloadKey.namespace(), resources,
                        Boolean.TRUE.equals(projectedConfig.get("optional")));
                Map<String, Object> projectedSecret = asMap(source.get("secret"));
                reference(findings, "SECRET_MISSING", "HIGH", workloadKey, path + ".projected.sources[" + s + "].secret.name",
                        "Projected Secret was not found in this namespace.", "Add the Secret or correct the volume reference.",
                        "Secret", text(projectedSecret.get("name")), workloadKey.namespace(), resources,
                        Boolean.TRUE.equals(projectedSecret.get("optional")));
            }
        }

        inspectContainers(workloadKey, prefix, podSpec, resources, findings);
    }

    private void inspectContainers(ResourceKey key, String prefix, Map<String, Object> podSpec,
            Map<ResourceKey, Map<String, Object>> resources, List<Finding> findings) {
        Object[] groups = {podSpec.get("initContainers"), podSpec.get("containers")};
        String[] groupNames = {"initContainers", "containers"};
        for (int g = 0; g < groups.length; g++) {
            List<Object> containers = asList(groups[g]);
            for (int c = 0; c < containers.size(); c++) {
                Map<String, Object> container = asMap(containers.get(c));
                String base = prefix + "." + groupNames[g] + "[" + c + "]";
                List<Object> envFrom = asList(container.get("envFrom"));
                for (int i = 0; i < envFrom.size(); i++) {
                    Map<String, Object> source = asMap(envFrom.get(i));
                    Map<String, Object> config = asMap(source.get("configMapRef"));
                    reference(findings, "CONFIGMAP_MISSING", "HIGH", key, base + ".envFrom[" + i + "].configMapRef.name",
                            "Referenced ConfigMap was not found in this namespace.", "Add the ConfigMap or correct the environment reference.",
                            "ConfigMap", text(config.get("name")), key.namespace(), resources, Boolean.TRUE.equals(config.get("optional")));
                    Map<String, Object> secret = asMap(source.get("secretRef"));
                    reference(findings, "SECRET_MISSING", "HIGH", key, base + ".envFrom[" + i + "].secretRef.name",
                            "Referenced Secret was not found in this namespace.", "Add the Secret or correct the environment reference.",
                            "Secret", text(secret.get("name")), key.namespace(), resources, Boolean.TRUE.equals(secret.get("optional")));
                }
                List<Object> env = asList(container.get("env"));
                for (int i = 0; i < env.size(); i++) {
                    Map<String, Object> valueFrom = asMap(asMap(env.get(i)).get("valueFrom"));
                    Map<String, Object> config = asMap(valueFrom.get("configMapKeyRef"));
                    reference(findings, "CONFIGMAP_MISSING", "HIGH", key, base + ".env[" + i + "].valueFrom.configMapKeyRef.name",
                            "Referenced ConfigMap was not found in this namespace.", "Add the ConfigMap or correct the environment reference.",
                            "ConfigMap", text(config.get("name")), key.namespace(), resources, Boolean.TRUE.equals(config.get("optional")));
                    Map<String, Object> secret = asMap(valueFrom.get("secretKeyRef"));
                    reference(findings, "SECRET_MISSING", "HIGH", key, base + ".env[" + i + "].valueFrom.secretKeyRef.name",
                            "Referenced Secret was not found in this namespace.", "Add the Secret or correct the environment reference.",
                            "Secret", text(secret.get("name")), key.namespace(), resources, Boolean.TRUE.equals(secret.get("optional")));
                }
            }
        }
    }

    private void checkReference(List<Finding> findings, String rule, String severity, ResourceKey source,
            String path, ResourceKey target, Map<ResourceKey, Map<String, Object>> resources,
            String message, String recommendation, boolean optional) {
        if (target.name().isBlank() || optional || resources.containsKey(target)) return;
        add(findings, rule, severity, source, path, message, recommendation);
    }

    private void reference(List<Finding> findings, String rule, String severity, ResourceKey source,
            String path, String message, String recommendation, String targetKind, String targetName,
            String namespace, Map<ResourceKey, Map<String, Object>> resources, boolean optional) {
        checkReference(findings, rule, severity, source, path,
                new ResourceKey(targetKind, namespace, targetName), resources, message, recommendation, optional);
    }

    private Map<String, Object> podLabels(String kind, Map<String, Object> resource) {
        if ("Pod".equals(kind)) return asMap(asMap(resource.get("metadata")).get("labels"));
        Map<String, Object> template = asMap(asMap(resource.get("spec")).get("template"));
        if ("CronJob".equals(kind)) {
            Map<String, Object> jobTemplate = asMap(asMap(resource.get("spec")).get("jobTemplate"));
            template = asMap(asMap(jobTemplate.get("spec")).get("template"));
        }
        return asMap(asMap(template.get("metadata")).get("labels"));
    }

    private boolean selectorMatches(Map<String, Object> selector, Map<String, Object> labels) {
        return !labels.isEmpty() && selector.entrySet().stream()
                .allMatch(entry -> text(labels.get(entry.getKey())).equals(text(entry.getValue())));
    }

    private boolean isPodResource(String kind) {
        return List.of("Pod", "Deployment", "StatefulSet", "DaemonSet", "ReplicaSet", "Job", "CronJob").contains(kind);
    }

    private boolean isWorkload(String kind) {
        return isPodResource(kind);
    }

    private Map<String, Object> podSpec(String kind, Map<String, Object> resource) {
        Map<String, Object> spec = asMap(resource.get("spec"));
        if ("Pod".equals(kind)) return spec;
        if ("CronJob".equals(kind)) {
            Map<String, Object> jobTemplate = asMap(spec.get("jobTemplate"));
            Map<String, Object> jobSpec = asMap(jobTemplate.get("spec"));
            Map<String, Object> template = asMap(jobSpec.get("template"));
            return asMap(template.get("spec"));
        }
        return asMap(asMap(spec.get("template")).get("spec"));
    }

    private void add(List<Finding> findings, String rule, String severity, ResourceKey resource,
            String path, String message, String recommendation) {
        findings.add(new Finding(rule, severity, resource.label(), path, message, recommendation));
    }

    private Map<String, Object> asMap(Object value) {
        if (!(value instanceof Map<?, ?> input)) return new LinkedHashMap<>();
        Map<String, Object> result = new LinkedHashMap<>();
        input.forEach((key, item) -> { if (key instanceof String name) result.put(name, item); });
        return result;
    }

    private List<Object> asList(Object value) {
        if (!(value instanceof List<?> input)) return List.of();
        return new ArrayList<>(input);
    }

    private String text(Object value) { return value == null ? "" : value.toString().trim(); }
    private boolean blank(String value) { return value == null || value.isBlank(); }

    private record ResourceKey(String kind, String namespace, String name) {
        String label() { return kind + "/" + name + (namespace.isBlank() ? "" : " (" + namespace + ")"); }
    }
}
