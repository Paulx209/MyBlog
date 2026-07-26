package cn.timothy.blog.service;

import cn.timothy.blog.api.dto.GitHubProfileResponse;
import cn.timothy.blog.api.dto.GitHubProjectCollectionResponse;
import cn.timothy.blog.api.dto.GitHubRepositoryResponse;
import cn.timothy.blog.config.BlogGitHubProperties;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Duration;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import org.springframework.http.HttpHeaders;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;

@Component
public class GitHubProjectClient {

    private static final String API_ROOT = "https://api.github.com";

    private final RestClient restClient;
    private final ObjectMapper objectMapper;
    private final int maxRepositories;

    public GitHubProjectClient(BlogGitHubProperties properties, ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
        this.maxRepositories = Math.max(1, properties.getMaxRepositories());

        Duration timeout = Duration.ofSeconds(Math.max(1, properties.getTimeoutSeconds()));
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(timeout);
        requestFactory.setReadTimeout(timeout);

        RestClient.Builder builder = RestClient.builder()
            .baseUrl(API_ROOT)
            .requestFactory(requestFactory)
            .defaultHeader(HttpHeaders.ACCEPT, "application/vnd.github+json")
            .defaultHeader(HttpHeaders.USER_AGENT, "sonicge-personal-blog")
            .defaultHeader("X-GitHub-Api-Version", "2022-11-28");
        if (StringUtils.hasText(properties.getToken())) {
            builder.defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer " + properties.getToken().trim());
        }
        this.restClient = builder.build();
    }

    public GitHubProjectCollectionResponse fetch(String username) {
        JsonNode profileJson = getJson("/users/{username}", username);
        JsonNode repositoriesJson = getJson(
            "/users/{username}/repos?type=owner&sort=pushed&direction=desc&per_page=100",
            username
        );
        return new GitHubProjectCollectionResponse(
            toProfile(profileJson),
            toRepositories(repositoriesJson)
        );
    }

    private JsonNode getJson(String path, String username) {
        String body = restClient.get()
            .uri(path, username)
            .retrieve()
            .body(String.class);
        if (!StringUtils.hasText(body)) {
            throw new IllegalStateException("GitHub returned an empty response");
        }
        try {
            return objectMapper.readTree(body);
        } catch (Exception ex) {
            throw new IllegalStateException("GitHub returned invalid JSON", ex);
        }
    }

    private GitHubProfileResponse toProfile(JsonNode node) {
        return new GitHubProfileResponse(
            text(node, "login", ""),
            text(node, "html_url", ""),
            text(node, "avatar_url", ""),
            nullableText(node, "bio"),
            node.path("public_repos").asInt(0),
            node.path("followers").asInt(0)
        );
    }

    private List<GitHubRepositoryResponse> toRepositories(JsonNode root) {
        if (!root.isArray()) {
            return List.of();
        }

        List<GitHubRepositoryResponse> repositories = new ArrayList<>();
        for (JsonNode node : root) {
            if (node.path("fork").asBoolean(false)
                || node.path("archived").asBoolean(false)
                || node.path("disabled").asBoolean(false)) {
                continue;
            }
            long id = node.path("id").asLong(0);
            String name = text(node, "name", "");
            String htmlUrl = text(node, "html_url", "");
            if (id <= 0 || name.isBlank() || htmlUrl.isBlank()) {
                continue;
            }
            repositories.add(new GitHubRepositoryResponse(
                id,
                name,
                text(node, "full_name", name),
                htmlUrl,
                nullableText(node, "description"),
                nullableText(node, "homepage"),
                nullableText(node, "language"),
                node.path("stargazers_count").asInt(0),
                node.path("forks_count").asInt(0),
                topics(node.path("topics")),
                instant(node.path("pushed_at").asText(""))
            ));
            if (repositories.size() >= maxRepositories) {
                break;
            }
        }
        return List.copyOf(repositories);
    }

    private List<String> topics(JsonNode root) {
        if (!root.isArray()) {
            return List.of();
        }
        List<String> topics = new ArrayList<>();
        for (JsonNode node : root) {
            String topic = node.asText("").trim();
            if (!topic.isBlank()) {
                topics.add(topic);
            }
        }
        return List.copyOf(topics);
    }

    private Instant instant(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        try {
            return Instant.parse(value);
        } catch (DateTimeParseException ex) {
            return null;
        }
    }

    private String text(JsonNode node, String field, String fallback) {
        String value = node.path(field).asText(fallback).trim();
        return value.isBlank() ? fallback : value;
    }

    private String nullableText(JsonNode node, String field) {
        String value = node.path(field).asText("").trim();
        return value.isBlank() ? null : value;
    }
}
