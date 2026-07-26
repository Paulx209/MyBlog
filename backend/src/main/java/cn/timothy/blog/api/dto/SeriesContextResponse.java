package cn.timothy.blog.api.dto;

import cn.timothy.blog.domain.SeriesProgressStatus;
import cn.timothy.blog.domain.SeriesStatus;

public record SeriesContextResponse(
    Long id,
    String title,
    String slug,
    SeriesStatus status,
    SeriesProgressStatus progressStatus,
    int currentChapterNumber,
    int chapterCount,
    SeriesChapterLinkResponse previousChapter,
    SeriesChapterLinkResponse nextChapter
) {
}
