package cn.timothy.blog.api.dto;

public record SiteProfileResponse(
    Long id,
    String siteName,
    String displayName,
    String avatarUrl,
    String bootCoverImageUrl,
    String slogan,
    String bio,
    String email,
    String location,
    String blogSince,
    String githubUrl,
    String twitterUrl,
    String rssUrl
) {
}
