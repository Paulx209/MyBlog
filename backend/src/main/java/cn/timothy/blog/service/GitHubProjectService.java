package cn.timothy.blog.service;

import cn.timothy.blog.api.dto.GitHubProfileResponse;
import cn.timothy.blog.api.dto.GitHubProjectCollectionResponse;
import cn.timothy.blog.api.dto.GitHubRepositoryResponse;
import cn.timothy.blog.config.BlogGitHubProperties;
import cn.timothy.blog.repository.SiteProfileRepository;
import java.net.URI;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Service
public class GitHubProjectService {

    private static final Logger LOGGER = LoggerFactory.getLogger(GitHubProjectService.class);
    private static final String DEFAULT_USERNAME = "Paulx209";

    private final GitHubProjectClient gitHubProjectClient;
    private final SiteProfileRepository siteProfileRepository;
    private final Duration cacheDuration;
    private final Object cacheLock = new Object();
    private volatile CacheEntry cacheEntry;

    public GitHubProjectService(
        GitHubProjectClient gitHubProjectClient,
        SiteProfileRepository siteProfileRepository,
        BlogGitHubProperties properties
    ) {
        this.gitHubProjectClient = gitHubProjectClient;
        this.siteProfileRepository = siteProfileRepository;
        this.cacheDuration = Duration.ofMinutes(Math.max(1, properties.getCacheMinutes()));
    }

    public GitHubProjectCollectionResponse getProjects() {
        String username = configuredUsername();
        Instant now = Instant.now();
        CacheEntry current = cacheEntry;
        if (isFresh(current, username, now)) {
            return current.response();
        }

        synchronized (cacheLock) {
            current = cacheEntry;
            if (isFresh(current, username, now)) {
                return current.response();
            }
            try {
                GitHubProjectCollectionResponse response = gitHubProjectClient.fetch(username);
                cacheEntry = new CacheEntry(username, response, now.plus(cacheDuration));
                return response;
            } catch (Exception ex) {
                LOGGER.warn(
                    "GITHUB_PROJECT_SYNC using fallback snapshot username={} reason={}",
                    username,
                    ex.getClass().getSimpleName()
                );
                GitHubProjectCollectionResponse fallback = current != null && current.username().equalsIgnoreCase(username)
                    ? current.response()
                    : snapshot(username);
                cacheEntry = new CacheEntry(username, fallback, now.plus(cacheDuration));
                return fallback;
            }
        }
    }

    private boolean isFresh(CacheEntry entry, String username, Instant now) {
        return entry != null
            && entry.username().equalsIgnoreCase(username)
            && entry.expiresAt().isAfter(now);
    }

    private String configuredUsername() {
        return siteProfileRepository.findFirstByOrderByIdAsc()
            .map(profile -> usernameFromUrl(profile.getGithubUrl()))
            .filter(StringUtils::hasText)
            .orElse(DEFAULT_USERNAME);
    }

    private String usernameFromUrl(String value) {
        if (!StringUtils.hasText(value)) {
            return "";
        }
        try {
            URI uri = URI.create(value.trim());
            String host = uri.getHost();
            if (host == null || !(host.equalsIgnoreCase("github.com") || host.equalsIgnoreCase("www.github.com"))) {
                return "";
            }
            for (String part : uri.getPath().split("/")) {
                if (!part.isBlank()) {
                    return part.matches("[A-Za-z0-9-]{1,39}") ? part : "";
                }
            }
        } catch (IllegalArgumentException ex) {
            return "";
        }
        return "";
    }

    private GitHubProjectCollectionResponse snapshot(String username) {
        if (!DEFAULT_USERNAME.equalsIgnoreCase(username)) {
            return new GitHubProjectCollectionResponse(
                new GitHubProfileResponse(
                    username,
                    "https://github.com/" + username,
                    "",
                    null,
                    0,
                    0
                ),
                List.of()
            );
        }

        return new GitHubProjectCollectionResponse(
            new GitHubProfileResponse(
                DEFAULT_USERNAME,
                "https://github.com/Paulx209",
                "https://avatars.githubusercontent.com/u/163737429?v=4",
                null,
                13,
                0
            ),
            List.of(
                repository(-1, "mini-agent", "what's a good agent?", "Java", 0, "2026-07-15T13:40:09Z"),
                repository(-2, "MyBlog", "My Home", null, 0, "2026-06-18T10:23:59Z"),
                repository(-3, "smater-charger", "基于实时监测和占位预警功能的充电桩系统平台", "Vue", 1, "2026-06-09T14:03:59Z"),
                repository(-4, "java-playground", "算法每日一题", "Java", 1, "2026-05-18T13:48:45Z"),
                repository(-5, "mini-spring", "简化版 Spring 框架学习与开发", "Java", 1, "2026-04-05T15:44:59Z"),
                repository(-6, "mini-netty", "简化版 Netty 框架", "Java", 1, "2026-03-30T15:08:00Z"),
                repository(-7, "mini-spirngcloud", "简化版 Spring Cloud 框架", "Java", 1, "2026-01-15T01:23:03Z"),
                repository(-8, "springboot3", "深入浅出 Spring Boot 3", "Java", 0, "2026-01-05T01:21:47Z"),
                repository(-9, "get-ai-code-creator", "AI 零代码应用生成器（开发中）", null, 1, "2025-11-20T11:49:27Z"),
                repository(-10, "zh_picture_backend", "朝花智绘项目", "Java", 1, "2025-08-25T17:41:10Z")
            )
        );
    }

    private GitHubRepositoryResponse repository(
        long id,
        String name,
        String description,
        String language,
        int stars,
        String pushedAt
    ) {
        return new GitHubRepositoryResponse(
            id,
            name,
            DEFAULT_USERNAME + "/" + name,
            "https://github.com/" + DEFAULT_USERNAME + "/" + name,
            description,
            null,
            language,
            stars,
            0,
            List.of(),
            Instant.parse(pushedAt)
        );
    }

    private record CacheEntry(
        String username,
        GitHubProjectCollectionResponse response,
        Instant expiresAt
    ) {
    }
}
