package cn.timothy.blog.api.dto;

import cn.timothy.blog.domain.SeriesProgressStatus;
import cn.timothy.blog.domain.SeriesStatus;
import java.time.LocalDateTime;
import java.util.List;

public record AdminSeriesDetailResponse(
    Long id,
    String title,
    String slug,
    String description,
    String coverUrl,
    SeriesStatus status,
    SeriesProgressStatus progressStatus,
    int totalChapterCount,
    int publishedChapterCount,
    LocalDateTime createdAt,
    LocalDateTime updatedAt,
    List<SeriesChapterResponse> chapters
) {
}
