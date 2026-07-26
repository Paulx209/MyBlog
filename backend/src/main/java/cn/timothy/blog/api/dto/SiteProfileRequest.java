package cn.timothy.blog.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SiteProfileRequest(
    @NotBlank @Size(max = 80) String siteName,
    @NotBlank @Size(max = 64) String displayName,
    @Size(max = 500) String avatarUrl,
    @Size(max = 500) String bootCoverImageUrl,
    @Size(max = 120) String slogan,
    String bio,
    @Size(max = 120) String email,
    @Size(max = 120) String location,
    @Size(max = 32) String blogSince,
    @Size(max = 500) String githubUrl,
    @Size(max = 500) String twitterUrl,
    @Size(max = 500) String rssUrl
) {
}
