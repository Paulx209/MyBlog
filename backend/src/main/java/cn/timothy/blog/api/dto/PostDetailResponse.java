package cn.timothy.blog.api.dto;

import cn.timothy.blog.domain.PostStatus;
import java.time.LocalDateTime;
import java.util.List;

public record PostDetailResponse(
    Long id,
    String title,
    String slug,
    String summary,
    String contentMarkdown,
    String coverUrl,
    PostStatus status,
    boolean commentsEnabled,
    LocalDateTime publishedAt,
    LocalDateTime createdAt,
    LocalDateTime updatedAt,
    CategoryResponse category,
    List<TagResponse> tags,
    SeriesContextResponse seriesContext
) {
}
