package cn.timothy.blog.api.dto;

public record UserResponse(
    Long id,
    String username,
    String displayName
) {
}
