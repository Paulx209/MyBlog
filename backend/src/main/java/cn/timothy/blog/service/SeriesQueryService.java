package cn.timothy.blog.service;

import cn.timothy.blog.api.dto.SeriesContextResponse;
import cn.timothy.blog.api.dto.SeriesDetailResponse;
import cn.timothy.blog.api.dto.SeriesSummaryResponse;
import cn.timothy.blog.domain.PostStatus;
import cn.timothy.blog.domain.Series;
import cn.timothy.blog.domain.SeriesChapter;
import cn.timothy.blog.domain.SeriesStatus;
import cn.timothy.blog.repository.SeriesChapterRepository;
import cn.timothy.blog.repository.SeriesRepository;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SeriesQueryService {

    private final SeriesRepository seriesRepository;
    private final SeriesChapterRepository chapterRepository;
    private final SeriesMapper mapper;

    public SeriesQueryService(
        SeriesRepository seriesRepository,
        SeriesChapterRepository chapterRepository,
        SeriesMapper mapper
    ) {
        this.seriesRepository = seriesRepository;
        this.chapterRepository = chapterRepository;
        this.mapper = mapper;
    }

    @Transactional(readOnly = true)
    public List<SeriesSummaryResponse> listPublishedSeries() {
        List<SeriesSummaryResponse> responses = new ArrayList<>();
        for (Series series : seriesRepository.findByStatusOrderByUpdatedAtDesc(SeriesStatus.PUBLISHED)) {
            List<SeriesChapter> chapters = publishedChapters(series.getId());
            if (!chapters.isEmpty()) {
                responses.add(mapper.toPublicSummary(series, chapters));
            }
        }
        return responses;
    }

    @Transactional(readOnly = true)
    public SeriesDetailResponse getPublishedSeries(String slug) {
        Series series = seriesRepository.findBySlug(slug)
            .filter(candidate -> candidate.getStatus() == SeriesStatus.PUBLISHED)
            .orElseThrow(() -> BlogException.notFound("专栏不存在或未发布"));
        List<SeriesChapter> chapters = publishedChapters(series.getId());
        if (chapters.isEmpty()) {
            throw BlogException.notFound("专栏暂无已发布章节");
        }
        return mapper.toPublicDetail(series, chapters);
    }

    @Transactional(readOnly = true)
    public SeriesContextResponse contextForPublishedPost(Long postId) {
        return chapterRepository.findByPostId(postId)
            .filter(chapter -> chapter.getSeries().getStatus() == SeriesStatus.PUBLISHED)
            .map(chapter -> {
                List<SeriesChapter> chapters = publishedChapters(chapter.getSeries().getId());
                return mapper.toContext(chapter.getSeries(), chapters, postId);
            })
            .orElse(null);
    }

    private List<SeriesChapter> publishedChapters(Long seriesId) {
        return chapterRepository.findBySeriesIdOrderBySortOrderAscIdAsc(seriesId).stream()
            .filter(chapter -> chapter.getPost().getStatus() == PostStatus.PUBLISHED)
            .toList();
    }
}
