package cn.timothy.blog.service;

import cn.timothy.blog.api.dto.AdminSeriesDetailResponse;
import cn.timothy.blog.api.dto.AdminSeriesSummaryResponse;
import cn.timothy.blog.api.dto.SeriesChapterLinkResponse;
import cn.timothy.blog.api.dto.SeriesChapterResponse;
import cn.timothy.blog.api.dto.SeriesContextResponse;
import cn.timothy.blog.api.dto.SeriesDetailResponse;
import cn.timothy.blog.api.dto.SeriesSummaryResponse;
import cn.timothy.blog.domain.PostStatus;
import cn.timothy.blog.domain.Series;
import cn.timothy.blog.domain.SeriesChapter;
import java.util.List;
import java.util.stream.IntStream;
import org.springframework.stereotype.Component;

@Component
public class SeriesMapper {

    private final BlogMapper blogMapper;

    public SeriesMapper(BlogMapper blogMapper) {
        this.blogMapper = blogMapper;
    }

    public SeriesSummaryResponse toPublicSummary(Series series, List<SeriesChapter> chapters) {
        return new SeriesSummaryResponse(
            series.getId(),
            series.getTitle(),
            series.getSlug(),
            series.getDescription(),
            series.getCoverUrl(),
            series.getProgressStatus(),
            chapters.size(),
            chapters.stream().map(chapter -> chapter.getPost().getSlug()).toList(),
            series.getUpdatedAt()
        );
    }

    public SeriesDetailResponse toPublicDetail(Series series, List<SeriesChapter> chapters) {
        return new SeriesDetailResponse(
            series.getId(),
            series.getTitle(),
            series.getSlug(),
            series.getDescription(),
            series.getCoverUrl(),
            series.getProgressStatus(),
            chapters.size(),
            chapters.stream().map(chapter -> chapter.getPost().getSlug()).toList(),
            series.getUpdatedAt(),
            toChapterResponses(chapters)
        );
    }

    public AdminSeriesSummaryResponse toAdminSummary(Series series, List<SeriesChapter> chapters) {
        return new AdminSeriesSummaryResponse(
            series.getId(),
            series.getTitle(),
            series.getSlug(),
            series.getDescription(),
            series.getCoverUrl(),
            series.getStatus(),
            series.getProgressStatus(),
            chapters.size(),
            publishedChapterCount(chapters),
            series.getCreatedAt(),
            series.getUpdatedAt()
        );
    }

    public AdminSeriesDetailResponse toAdminDetail(Series series, List<SeriesChapter> chapters) {
        return new AdminSeriesDetailResponse(
            series.getId(),
            series.getTitle(),
            series.getSlug(),
            series.getDescription(),
            series.getCoverUrl(),
            series.getStatus(),
            series.getProgressStatus(),
            chapters.size(),
            publishedChapterCount(chapters),
            series.getCreatedAt(),
            series.getUpdatedAt(),
            toChapterResponses(chapters)
        );
    }

    public SeriesContextResponse toContext(Series series, List<SeriesChapter> chapters, Long currentPostId) {
        int currentIndex = IntStream.range(0, chapters.size())
            .filter(index -> chapters.get(index).getPost().getId().equals(currentPostId))
            .findFirst()
            .orElse(-1);
        if (currentIndex < 0) {
            return null;
        }

        return new SeriesContextResponse(
            series.getId(),
            series.getTitle(),
            series.getSlug(),
            series.getStatus(),
            series.getProgressStatus(),
            currentIndex + 1,
            chapters.size(),
            currentIndex > 0 ? toChapterLink(chapters.get(currentIndex - 1), currentIndex) : null,
            currentIndex < chapters.size() - 1 ? toChapterLink(chapters.get(currentIndex + 1), currentIndex + 2) : null
        );
    }

    private List<SeriesChapterResponse> toChapterResponses(List<SeriesChapter> chapters) {
        return IntStream.range(0, chapters.size())
            .mapToObj(index -> new SeriesChapterResponse(index + 1, blogMapper.toPostSummary(chapters.get(index).getPost())))
            .toList();
    }

    private SeriesChapterLinkResponse toChapterLink(SeriesChapter chapter, int number) {
        return new SeriesChapterLinkResponse(number, chapter.getPost().getTitle(), chapter.getPost().getSlug());
    }

    private int publishedChapterCount(List<SeriesChapter> chapters) {
        return (int) chapters.stream()
            .filter(chapter -> chapter.getPost().getStatus() == PostStatus.PUBLISHED)
            .count();
    }
}
