package com.capstone.parity.service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

import org.springframework.stereotype.Service;

import com.capstone.parity.api.DeploymentReadinessRequest.DeploymentFile;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

/** Reads a small, curated set of configuration files from a public GitHub repository. */
@Service
public class GithubRepositoryReader {
    private static final int MAX_REPOSITORY_FILES = 8;
    private static final int MAX_REPOSITORY_CHARS = 22_000;
    private static final int MAX_TREE_BYTES = 2_000_000;
    private static final int MAX_BLOB_RESPONSE_BYTES = 100_000;
    private static final Pattern SEGMENT = Pattern.compile("[A-Za-z0-9_.-]{1,100}");
    private static final Set<String> SKIP_NAMES = Set.of(".env", ".env.local", ".npmrc", ".pypirc");
    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .followRedirects(HttpClient.Redirect.NEVER)
            .build();

    private final ObjectMapper mapper;

    public GithubRepositoryReader(ObjectMapper mapper) {
        this.mapper = mapper;
    }

    public List<DeploymentFile> fetchPublicRepositoryFiles(String repositoryUrl, String branch, String githubToken) {
        Repository repository = parseRepository(repositoryUrl);
        String encodedBranch = URLEncoder.encode(branch, StandardCharsets.UTF_8).replace("+", "%20");
        String treeUrl = "https://api.github.com/repos/" + repository.owner() + "/" + repository.name()
                + "/git/trees/" + encodedBranch + "?recursive=1";
        try {
            JsonNode treeResponse = getJson(treeUrl, MAX_TREE_BYTES, githubToken);
            JsonNode entries = treeResponse.path("tree");
            if (!entries.isArray()) throw new IllegalArgumentException("GitHub did not return a repository file tree for this branch.");

            List<JsonNode> candidates = new ArrayList<>();
            entries.forEach(entry -> {
                String path = entry.path("path").asText("");
                if (entry.path("type").asText().equals("blob") && isReviewable(path)
                        && entry.path("size").asLong(Long.MAX_VALUE) <= 12_000) {
                    candidates.add(entry);
                }
            });
            candidates.sort(Comparator
                    .comparingInt((JsonNode entry) -> priority(entry.path("path").asText()))
                    .thenComparing(entry -> entry.path("path").asText()));

            List<DeploymentFile> files = new ArrayList<>();
            int totalChars = 0;
            for (JsonNode entry : candidates) {
                if (files.size() >= MAX_REPOSITORY_FILES || totalChars >= MAX_REPOSITORY_CHARS) break;
                String path = entry.path("path").asText();
                String sha = entry.path("sha").asText();
                if (!sha.matches("(?i)[a-f0-9]{40,64}")) continue;
                try {
                    JsonNode blob = getJson("https://api.github.com/repos/" + repository.owner() + "/"
                            + repository.name() + "/git/blobs/" + sha, MAX_BLOB_RESPONSE_BYTES, githubToken);
                    if (!"base64".equals(blob.path("encoding").asText())) continue;
                    byte[] contentBytes = Base64.getMimeDecoder().decode(blob.path("content").asText());
                    String content = new String(contentBytes, StandardCharsets.UTF_8);
                    if (content.isBlank() || content.length() > 12_000
                            || totalChars + content.length() > MAX_REPOSITORY_CHARS) continue;
                    files.add(new DeploymentFile(path, content));
                    totalChars += content.length();
                } catch (IOException | InterruptedException | IllegalArgumentException exception) {
                    if (exception instanceof InterruptedException) Thread.currentThread().interrupt();
                    // A single oversized, binary, or unavailable file should not block reviewing the rest.
                }
            }
            if (files.isEmpty()) {
                throw new IllegalArgumentException("No supported deployment or application files were found on that public GitHub branch.");
            }
            return List.copyOf(files);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("GitHub repository fetch was interrupted. Please try again.", exception);
        } catch (IOException exception) {
            throw new IllegalStateException("Could not fetch the public GitHub repository. Check the repository, branch, and GitHub availability.", exception);
        }
    }

    private JsonNode getJson(String url, int byteLimit, String githubToken) throws IOException, InterruptedException {
        HttpRequest.Builder requestBuilder = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(8))
                .header("Accept", "application/vnd.github+json")
                .header("X-GitHub-Api-Version", "2022-11-28")
                .header("User-Agent", "Environment-Parity-Deployment-Reviewer")
                .GET();
        if (githubToken != null && !githubToken.isBlank()) {
            requestBuilder.header("Authorization", "Bearer " + githubToken.trim());
        }
        HttpResponse<InputStream> response = HTTP.send(requestBuilder.build(), HttpResponse.BodyHandlers.ofInputStream());
        try (InputStream body = response.body()) {
            byte[] bytes = readLimited(body, byteLimit);
            if (response.statusCode() == 401) throw new IllegalArgumentException("GitHub rejected the token. Check that it is active and has Contents: Read access to this repository.");
            if (response.statusCode() == 404) throw new IllegalArgumentException("GitHub could not find that repository or branch. For a private repository, provide a token with Contents: Read access and grant it access to that repository.");
            if (response.statusCode() == 403 && "0".equals(response.headers().firstValue("X-RateLimit-Remaining").orElse(""))) {
                throw new IllegalStateException("GitHub API rate limit reached. Wait a little and try again.");
            }
            if (response.statusCode() == 403) throw new IllegalArgumentException("GitHub denied access. Check the token's repository access and Contents: Read permission.");
            if (response.statusCode() == 429) throw new IllegalStateException("GitHub API rate limit reached. Wait a little and try again.");
            if (response.statusCode() < 200 || response.statusCode() >= 300) throw new IllegalStateException("GitHub returned HTTP " + response.statusCode() + " while fetching repository files.");
            try { return mapper.readTree(bytes); }
            catch (IOException exception) { throw new IllegalArgumentException("GitHub returned an invalid repository response.", exception); }
        }
    }

    private byte[] readLimited(InputStream input, int limit) throws IOException {
        ByteArrayOutputStream output = new ByteArrayOutputStream(Math.min(limit, 8192));
        byte[] buffer = new byte[8192];
        int total = 0;
        int read;
        while ((read = input.read(buffer)) != -1) {
            total += read;
            if (total > limit) throw new IllegalArgumentException("GitHub response exceeded the configured review size limit.");
            output.write(buffer, 0, read);
        }
        return output.toByteArray();
    }

    private Repository parseRepository(String repositoryUrl) {
        try {
            URI uri = URI.create(repositoryUrl.trim());
            if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null
                    || !(uri.getHost().equalsIgnoreCase("github.com") || uri.getHost().equalsIgnoreCase("www.github.com"))
                    || uri.getPort() != -1 || uri.getUserInfo() != null || uri.getQuery() != null || uri.getFragment() != null) {
                throw new IllegalArgumentException("Enter a public GitHub repository URL such as https://github.com/owner/repository.");
            }
            String[] segments = uri.getPath().replaceAll("^/+|/+$", "").split("/");
            if (segments.length != 2 || !SEGMENT.matcher(segments[0]).matches()) {
                throw new IllegalArgumentException("Use the repository root URL, for example https://github.com/owner/repository.");
            }
            String name = segments[1].replaceFirst("(?i)\\.git$", "");
            if (!SEGMENT.matcher(name).matches() || segments[0].equals(".") || segments[0].equals("..")
                    || name.equals(".") || name.equals("..")) {
                throw new IllegalArgumentException("The GitHub repository URL contains an invalid owner or repository name.");
            }
            return new Repository(segments[0], name);
        } catch (IllegalArgumentException exception) {
            if (exception.getMessage() != null && exception.getMessage().startsWith("Enter a public GitHub")) throw exception;
            if (exception.getMessage() != null && (exception.getMessage().startsWith("Use the repository")
                    || exception.getMessage().startsWith("The GitHub repository"))) throw exception;
            throw new IllegalArgumentException("Enter a valid public GitHub repository URL.");
        }
    }

    private boolean isReviewable(String path) {
        String file = path.substring(path.lastIndexOf('/') + 1).toLowerCase(Locale.ROOT);
        String normalized = path.toLowerCase(Locale.ROOT);
        if (SKIP_NAMES.contains(file) || file.startsWith(".env") || normalized.contains("/secret/")) return false;
        if (file.equals("dockerfile") || file.startsWith("dockerfile.") || file.equals("compose")
                || file.startsWith("docker-compose") || file.equals("compose.yaml") || file.equals("compose.yml")
                || file.equals("package.json") || file.equals("pom.xml") || file.equals("build.gradle")
                || file.equals("build.gradle.kts") || file.equals("requirements.txt") || file.equals("pyproject.toml")
                || file.equals("go.mod") || file.equals("cargo.toml") || file.equals("procfile")
                || file.equals("render.yaml") || file.equals("vercel.json") || file.equals("makefile")
                || file.startsWith("application.") || file.startsWith("application-")
                || file.equals("nginx.conf") || file.equals("chart.yaml") || file.equals("values.yaml")
                || file.equals("values.yml") || file.endsWith(".tf")) return true;
        return (normalized.startsWith(".github/workflows/") || normalized.startsWith("k8s/")
                || normalized.startsWith("kubernetes/") || normalized.startsWith("deploy/")
                || normalized.startsWith("helm/") || normalized.startsWith("charts/"))
                && (file.endsWith(".yaml") || file.endsWith(".yml") || file.endsWith(".json") || file.endsWith(".tf"));
    }

    private int priority(String path) {
        String normalized = path.toLowerCase(Locale.ROOT);
        String file = normalized.substring(normalized.lastIndexOf('/') + 1);
        if (file.equals("dockerfile") || file.startsWith("dockerfile.") || file.startsWith("docker-compose") || file.equals("compose.yaml") || file.equals("compose.yml")) return 0;
        if (normalized.startsWith("k8s/") || normalized.startsWith("kubernetes/") || normalized.startsWith("helm/") || normalized.startsWith("charts/")) return 1;
        if (normalized.startsWith(".github/workflows/")) return 2;
        if (file.equals("pom.xml") || file.equals("package.json") || file.equals("pyproject.toml") || file.equals("requirements.txt") || file.equals("go.mod")) return 3;
        if (file.startsWith("application." ) || file.startsWith("application-")) return 4;
        return 5;
    }

    private record Repository(String owner, String name) {}
}
