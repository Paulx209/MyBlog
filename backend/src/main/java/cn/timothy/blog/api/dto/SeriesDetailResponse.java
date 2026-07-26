package cn.timothy.blog.api.dto;

import cn.timothy.blog.domain.SeriesProgressStatus;
import java.time.LocalDateTime;
import java.util.List;

public record SeriesDetailResponse(
    Long id,
    String title,
    String slug,
    String description,
    String coverUrl,
    SeriesProgressStatus progressStatus,
    int chapterCount,
    List<String> chapterSlugs,
    LocalDateTime updatedAt,
    List<SeriesChapterResponse> chapters
) {
}
