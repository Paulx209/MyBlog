package cn.timothy.blog.api.dto;

import java.time.Instant;
import java.util.List;

public record GitHubRepositoryResponse(
    Long id,
    String name,
    String fullName,
    String htmlUrl,
    String description,
    String homepage,
    String language,
    int stars,
    int forks,
    List<String> topics,
    Instant pushedAt
) {
}
