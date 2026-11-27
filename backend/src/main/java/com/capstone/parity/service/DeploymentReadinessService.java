package com.capstone.parity.service;

import java.net.URI;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

import org.springframework.stereotype.Service;

import com.capstone.parity.ai.OllamaClient;
import com.capstone.parity.api.DeploymentReadinessRequest;
import com.capstone.parity.api.DeploymentReadinessRequest.DeploymentFile;
import com.capstone.parity.api.DeploymentReadinessResponse;
import com.capstone.parity.api.DeploymentReadinessResponse.Finding;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

@Service
public class DeploymentReadinessService {
    private static final int MAX_FILES = 12;
    private static final int MAX_TOTAL_CHARS = 30_000;
    private static final int MAX_USER_FILES = 4;
    private static final int MAX_USER_FILE_CHARS = 8_000;
    private static final Pattern SECRET_VALUE = Pattern.compile(
            "(?im)(\\b[A-Z0-9_.-]*(?:PASSWORD|PASSWD|SECRET|TOKEN|API[_-]?KEY|PRIVATE[_-]?KEY|ACCESS[_-]?KEY|CLIENT[_-]?SECRET)[A-Z0-9_.-]*\\s*[:=]\\s*)(\\\"[^\\\"]*\\\"|'[^']*'|[^\\s,;]+)");
    private static final Pattern SECRET_ENV_VALUE = Pattern.compile(
            "(?im)(-\\s*name\\s*:\\s*[^\\r\\n]*(?:PASSWORD|PASSWD|SECRET|TOKEN|API[_-]?KEY|PRIVATE[_-]?KEY|ACCESS[_-]?KEY|CLIENT[_-]?SECRET)[^\\r\\n]*\\r?\\n\\s*value\\s*:\\s*)([^\\r\\n]+)");
    private static final Pattern SECRET_RESOURCE = Pattern.compile("(?im)^\\s*kind\\s*:\\s*Secret\\s*$");
    private static final Pattern URI_PASSWORD = Pattern.compile("(?i)(://[^:/\\s]+:)[^@/\\s]+@");
    private static final Pattern PRIVATE_KEY = Pattern.compile(
            "(?is)-----BEGIN ([A-Z0-9 ]*PRIVATE KEY)-----.*?-----END \\1-----");

    private final OllamaClient ollama;
    private final ObjectMapper mapper;
    private final GithubRepositoryReader github;

    public DeploymentReadinessService(OllamaClient ollama, ObjectMapper mapper, GithubRepositoryReader github) {
        this.ollama = ollama;
        this.mapper = mapper;
        this.github = github;
    }

    public DeploymentReadinessResponse review(DeploymentReadinessRequest request, String githubToken) {
        validate(request, githubToken);
        List<DeploymentFile> fetched = github.fetchPublicRepositoryFiles(request.repositoryUrl(), request.branch(), githubToken);
        Map<String, DeploymentFile> combined = new java.util.LinkedHashMap<>();
        fetched.forEach(file -> combined.put(file.path(), file));
        List<DeploymentFile> manualFiles = request.files() == null ? List.of() : request.files();
        manualFiles.forEach(file -> combined.put(file.path().trim(), file));
        int fetchedIncluded = (int) fetched.stream()
                .filter(file -> manualFiles.stream().noneMatch(manual -> manual.path().trim().equals(file.path())))
                .count();
        if (combined.size() > MAX_FILES) {
            throw new IllegalArgumentException("The review found too many files. Limit manual additions to 4 files so repository configuration can be included.");
        }
        int combinedChars = combined.values().stream().mapToInt(file -> file.content().length()).sum();
        if (combinedChars > MAX_TOTAL_CHARS) {
            throw new IllegalArgumentException("Fetched repository files and manual additions must total 30,000 characters or fewer.");
        }
        List<Map<String, String>> files = combined.values().stream()
                .map(file -> Map.of("path", file.path().trim(), "content", redact(file.content())))
                .toList();
        String context;
        try {
            context = mapper.writeValueAsString(Map.of(
                    "applicationName", request.applicationName().trim(),
                    "repositoryUrl", request.repositoryUrl().trim(),
                    "branch", request.branch().trim(),
                    "repositoryFilesFetched", fetchedIncluded,
                    "files", files));
        } catch (Exception exception) {
            throw new IllegalStateException("Could not prepare deployment review input.", exception);
        }

        JsonNode result;
        try {
            String response = ollama.generateDeploymentReadinessReview(context);
            result = mapper.readTree(response);
        } catch (Exception exception) {
            throw new IllegalStateException("The AI review could not be completed. Check that the local AI service is running.", exception);
        }

        List<Finding> findings = new ArrayList<>();
        JsonNode modelFindings = result.path("findings");
        if (modelFindings.isArray()) {
            for (JsonNode item : modelFindings) {
                findings.add(new Finding(
                        value(item, "severity", "MEDIUM").toUpperCase(Locale.ROOT),
                        value(item, "filePath", ""), value(item, "issue", "Review this deployment setting."),
                        value(item, "failureImpact", ""), value(item, "recommendation", ""),
                        value(item, "correctedCode", "")));
            }
        }
        int riskScore = Math.max(0, Math.min(100, result.path("riskScore").asInt(0)));
        String readiness = value(result, "readiness", "NEEDS_CHANGES").toUpperCase(Locale.ROOT);
        if (!Set.of("READY", "NEEDS_CHANGES", "BLOCKED").contains(readiness)) readiness = "NEEDS_CHANGES";

        return new DeploymentReadinessResponse(
                request.applicationName().trim(), request.repositoryUrl().trim(), request.branch().trim(),
                readiness, riskScore, value(result, "summary", "Review completed."),
                List.copyOf(findings), stringList(result.path("deploymentSteps")),
                stringList(result.path("validationCommands")),
                combined.keySet().stream().toList(), fetchedIncluded,
                "The current public GitHub branch was fetched at review time. The AI reviewed the listed files only; no files or deployments were changed.");
    }

    private void validate(DeploymentReadinessRequest request, String githubToken) {
        if (request == null || blank(request.applicationName()) || blank(request.repositoryUrl())
                || blank(request.branch())) {
            throw new IllegalArgumentException("Application, public GitHub repository link, and branch are required.");
        }
        if (request.applicationName().length() > 120 || request.branch().length() > 120) {
            throw new IllegalArgumentException("Application name and branch must be 120 characters or fewer.");
        }
        if (githubToken != null && (githubToken.length() > 500 || githubToken.contains("\r") || githubToken.contains("\n"))) {
            throw new IllegalArgumentException("The GitHub token has an invalid format.");
        }
        try {
            URI uri = URI.create(request.repositoryUrl().trim());
            if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null
                    || uri.getUserInfo() != null || uri.getQuery() != null || uri.getFragment() != null) {
                throw new IllegalArgumentException("Use a public GitHub HTTPS repository URL without credentials or query parameters.");
            }
        } catch (IllegalArgumentException exception) {
            if (exception.getMessage() != null && exception.getMessage().startsWith("Use a public GitHub")) throw exception;
            throw new IllegalArgumentException("Enter a valid public GitHub repository URL.");
        }
        List<DeploymentFile> requestFiles = request.files() == null ? List.of() : request.files();
        if (requestFiles.size() > MAX_USER_FILES) throw new IllegalArgumentException("Add at most 4 manual files; the current GitHub branch is fetched automatically.");
        int total = 0;
        Set<String> paths = new HashSet<>();
        for (DeploymentReadinessRequest.DeploymentFile file : requestFiles) {
            if (file == null || blank(file.path()) || blank(file.content())) {
                throw new IllegalArgumentException("Every deployment file needs a path and file contents.");
            }
            if (file.path().length() > 240) throw new IllegalArgumentException("File paths must be 240 characters or fewer.");
            if (!paths.add(file.path().trim())) throw new IllegalArgumentException("Each deployment file path must be unique.");
            total += file.content().length();
        }
        if (total > MAX_USER_FILE_CHARS) throw new IllegalArgumentException("Manual files must total 8,000 characters or fewer; repository files are fetched automatically.");
    }

    private String redact(String content) {
        if (content.matches("(?is).*\\\"kind\\\"\\s*:\\s*\\\"Secret\\\".*")) {
            return "# Kubernetes Secret contents omitted from AI review to protect credentials.\n";
        }
        StringBuilder result = new StringBuilder();
        for (String document : content.split("(?m)(?=^---\\s*$)", -1)) {
            if (SECRET_RESOURCE.matcher(document).find()) {
                result.append("# Kubernetes Secret contents omitted from AI review to protect credentials.\n");
                continue;
            }
            String redacted = SECRET_VALUE.matcher(document).replaceAll("$1\"[REDACTED]\"");
            redacted = SECRET_ENV_VALUE.matcher(redacted).replaceAll("$1\"[REDACTED]\"");
            result.append(URI_PASSWORD.matcher(redacted).replaceAll("$1[REDACTED]@"));
        }
        return PRIVATE_KEY.matcher(result.toString()).replaceAll("[REDACTED PRIVATE KEY]");
    }

    private boolean blank(String value) { return value == null || value.isBlank(); }

    private String value(JsonNode node, String field, String fallback) {
        JsonNode value = node.path(field);
        return value.isTextual() && !value.asText().isBlank() ? value.asText() : fallback;
    }

    private List<String> stringList(JsonNode node) {
        if (!node.isArray()) return List.of();
        List<String> values = new ArrayList<>();
        node.forEach(item -> { if (item.isTextual() && !item.asText().isBlank()) values.add(item.asText()); });
        return List.copyOf(values);
    }
}
