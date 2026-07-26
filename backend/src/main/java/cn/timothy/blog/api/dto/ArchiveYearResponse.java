package cn.timothy.blog.api.dto;

import java.util.List;

public record ArchiveYearResponse(
    int year,
    List<PostSummaryResponse> posts
) {
}
