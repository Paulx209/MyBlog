package cn.timothy.blog.api.dto;

public record TagResponse(
    Long id,
    String name,
    String slug,
    long postCount
) {
}
