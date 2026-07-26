package cn.timothy.blog.api.dto;

public record SeriesChapterResponse(
    int number,
    PostSummaryResponse post
) {
}
