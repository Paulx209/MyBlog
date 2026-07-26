package cn.timothy.blog.api.dto;

public record GitHubProfileResponse(
    String login,
    String htmlUrl,
    String avatarUrl,
    String bio,
    int publicRepositoryCount,
    int followerCount
) {
}
