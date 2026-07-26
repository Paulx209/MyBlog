package cn.timothy.blog.api.dto;

import cn.timothy.blog.domain.PostStatus;
import java.time.LocalDateTime;
import java.util.List;

public record PostSummaryResponse(
    Long id,
    String title,
    String slug,
    String summary,
    String coverUrl,
    PostStatus status,
    LocalDateTime publishedAt,
    LocalDateTime createdAt,
    LocalDateTime updatedAt,
    CategoryResponse category,
    List<TagResponse> tags
) {
}
