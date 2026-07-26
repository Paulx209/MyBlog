package cn.timothy.blog.api.dto;

public record CategoryResponse(
    Long id,
    String name,
    String slug,
    String icon,
    String description,
    long postCount
) {
}
