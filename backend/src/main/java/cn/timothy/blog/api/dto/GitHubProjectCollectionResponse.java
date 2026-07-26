package cn.timothy.blog.api.dto;

import java.util.List;

public record GitHubProjectCollectionResponse(
    GitHubProfileResponse profile,
    List<GitHubRepositoryResponse> repositories
) {
}
