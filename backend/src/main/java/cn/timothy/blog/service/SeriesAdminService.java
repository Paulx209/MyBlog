package cn.timothy.blog.service;

import cn.timothy.blog.api.dto.AdminSeriesDetailResponse;
import cn.timothy.blog.api.dto.AdminSeriesSummaryResponse;
import cn.timothy.blog.api.dto.PostSummaryResponse;
import cn.timothy.blog.api.dto.SeriesContextResponse;
import cn.timothy.blog.api.dto.SeriesOrderRequest;
import cn.timothy.blog.api.dto.SeriesRequest;
import cn.timothy.blog.domain.Post;
import cn.timothy.blog.domain.PostStatus;
import cn.timothy.blog.domain.Series;
import cn.timothy.blog.domain.SeriesChapter;
import cn.timothy.blog.domain.SeriesProgressStatus;
import cn.timothy.blog.domain.SeriesStatus;
import cn.timothy.blog.repository.PostRepository;
import cn.timothy.blog.repository.SeriesChapterRepository;
import cn.timothy.blog.repository.SeriesRepository;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SeriesAdminService {

    private final SeriesRepository seriesRepository;
    private final SeriesChapterRepository chapterRepository;
    private final PostRepository postRepository;
    private final SeriesMapper mapper;
    private final BlogMapper blogMapper;
    private final ActivityLogService activityLogService;

    public SeriesAdminService(
        SeriesRepository seriesRepository,
        SeriesChapterRepository chapterRepository,
        PostRepository postRepository,
        SeriesMapper mapper,
        BlogMapper blogMapper,
        ActivityLogService activityLogService
    ) {
        this.seriesRepository = seriesRepository;
        this.chapterRepository = chapterRepository;
        this.postRepository = postRepository;
        this.mapper = mapper;
        this.blogMapper = blogMapper;
        this.activityLogService = activityLogService;
    }

    @Transactional(readOnly = true)
    public List<AdminSeriesSummaryResponse> listSeries() {
        return seriesRepository.findAllByOrderByUpdatedAtDesc().stream()
            .map(series -> mapper.toAdminSummary(series, chapters(series.getId())))
            .toList();
    }

    @Transactional(readOnly = true)
    public AdminSeriesDetailResponse getSeries(Long id) {
        Series series = getSeriesEntity(id);
        return mapper.toAdminDetail(series, chapters(id));
    }

    @Transactional(readOnly = true)
    public List<PostSummaryResponse> availablePosts() {
        return postRepository.findAllUnassignedToSeries().stream()
            .map(blogMapper::toPostSummary)
            .toList();
    }

    @Transactional
    public AdminSeriesDetailResponse createSeries(SeriesRequest request) {
        ensureSlugAvailable(request.slug(), null);
        Series series = new Series();
        applyRequest(series, request, true);
        ensurePublishable(series, List.of());
        Series saved = seriesRepository.save(series);
        activityLogService.record("CREATE_SERIES", "SERIES", saved.getId(), saved.getTitle(), "创建了专栏");
        return mapper.toAdminDetail(saved, List.of());
    }

    @Transactional
    public AdminSeriesDetailResponse updateSeries(Long id, SeriesRequest request) {
        Series series = getSeriesEntity(id);
        ensureSlugAvailable(request.slug(), id);
        applyRequest(series, request, false);
        List<SeriesChapter> chapters = chapters(id);
        ensurePublishable(series, chapters);
        Series saved = seriesRepository.save(series);
        activityLogService.record("UPDATE_SERIES", "SERIES", saved.getId(), saved.getTitle(), "更新了专栏");
        return mapper.toAdminDetail(saved, chapters);
    }

    @Transactional
    public AdminSeriesDetailResponse publishSeries(Long id) {
        Series series = getSeriesEntity(id);
        List<SeriesChapter> chapters = chapters(id);
        ensureHasPublishedChapter(chapters);
        series.setStatus(SeriesStatus.PUBLISHED);
        Series saved = seriesRepository.save(series);
        activityLogService.record("PUBLISH_SERIES", "SERIES", id, saved.getTitle(), "发布了专栏");
        return mapper.toAdminDetail(saved, chapters);
    }

    @Transactional
    public AdminSeriesDetailResponse unpublishSeries(Long id) {
        Series series = getSeriesEntity(id);
        series.setStatus(SeriesStatus.DRAFT);
        Series saved = seriesRepository.save(series);
        activityLogService.record("UNPUBLISH_SERIES", "SERIES", id, saved.getTitle(), "将专栏转为草稿");
        return mapper.toAdminDetail(saved, chapters(id));
    }

    @Transactional
    public void deleteSeries(Long id) {
        Series series = getSeriesEntity(id);
        chapterRepository.deleteBySeriesId(id);
        seriesRepository.delete(series);
        activityLogService.record("DELETE_SERIES", "SERIES", id, series.getTitle(), "删除了专栏");
    }

    @Transactional
    public AdminSeriesDetailResponse addChapter(Long seriesId, Long postId) {
        Series series = getSeriesEntity(seriesId);
        Post post = postRepository.findWithCategoryAndTagsById(postId)
            .orElseThrow(() -> BlogException.badRequest("文章不存在"));
        chapterRepository.findByPostId(postId).ifPresent(existing -> {
            throw BlogException.conflict("文章已属于专栏《" + existing.getSeries().getTitle() + "》");
        });

        SeriesChapter chapter = new SeriesChapter();
        chapter.setSeries(series);
        chapter.setPost(post);
        chapter.setSortOrder(chapterRepository.findMaxSortOrderBySeriesId(seriesId) + 1);
        chapterRepository.save(chapter);
        touch(series);
        activityLogService.record("ADD_SERIES_CHAPTER", "SERIES", seriesId, series.getTitle(), "添加了章节《" + post.getTitle() + "》");
        return getSeries(seriesId);
    }

    @Transactional
    public AdminSeriesDetailResponse removeChapter(Long seriesId, Long postId) {
        Series series = getSeriesEntity(seriesId);
        SeriesChapter chapter = chapterRepository.findBySeriesIdAndPostId(seriesId, postId)
            .orElseThrow(() -> BlogException.notFound("专栏章节不存在"));
        chapterRepository.delete(chapter);
        normalizeOrder(seriesId);
        touch(series);
        activityLogService.record("REMOVE_SERIES_CHAPTER", "SERIES", seriesId, series.getTitle(), "移除了章节《" + chapter.getPost().getTitle() + "》");
        return getSeries(seriesId);
    }

    @Transactional
    public AdminSeriesDetailResponse reorderChapters(Long seriesId, SeriesOrderRequest request) {
        Series series = getSeriesEntity(seriesId);
        List<SeriesChapter> current = chapters(seriesId);
        validateOrder(current, request.postIds());
        Map<Long, SeriesChapter> chaptersByPostId = current.stream()
            .collect(Collectors.toMap(
                chapter -> chapter.getPost().getId(),
                Function.identity(),
                (left, right) -> left,
                LinkedHashMap::new
            ));

        for (int index = 0; index < request.postIds().size(); index++) {
            chaptersByPostId.get(request.postIds().get(index)).setSortOrder(index + 1);
        }
        chapterRepository.saveAll(chaptersByPostId.values());
        touch(series);
        activityLogService.record("REORDER_SERIES", "SERIES", seriesId, series.getTitle(), "调整了章节顺序");
        return getSeries(seriesId);
    }

    @Transactional(readOnly = true)
    public SeriesContextResponse contextForAdminPost(Long postId) {
        return chapterRepository.findByPostId(postId)
            .map(chapter -> mapper.toContext(chapter.getSeries(), chapters(chapter.getSeries().getId()), postId))
            .orElse(null);
    }

    @Transactional
    public void detachPost(Long postId) {
        chapterRepository.findByPostId(postId).ifPresent(chapter -> {
            Series series = chapter.getSeries();
            chapterRepository.delete(chapter);
            normalizeOrder(series.getId());
            touch(series);
        });
    }

    @Transactional
    public void touchSeriesForPost(Long postId) {
        chapterRepository.findByPostId(postId).ifPresent(chapter -> touch(chapter.getSeries()));
    }

    private Series getSeriesEntity(Long id) {
        return seriesRepository.findById(id)
            .orElseThrow(() -> BlogException.notFound("专栏不存在"));
    }

    private List<SeriesChapter> chapters(Long seriesId) {
        return chapterRepository.findBySeriesIdOrderBySortOrderAscIdAsc(seriesId);
    }

    private void applyRequest(Series series, SeriesRequest request, boolean creating) {
        series.setTitle(request.title().trim());
        series.setSlug(request.slug().trim());
        series.setDescription(trimToNull(request.description()));
        series.setCoverUrl(trimToNull(request.coverUrl()));
        series.setStatus(request.status() == null
            ? (creating ? SeriesStatus.DRAFT : series.getStatus())
            : request.status());
        series.setProgressStatus(request.progressStatus() == null
            ? (creating ? SeriesProgressStatus.ONGOING : series.getProgressStatus())
            : request.progressStatus());
    }

    private void ensureSlugAvailable(String slug, Long currentId) {
        String normalized = slug.trim();
        seriesRepository.findBySlug(normalized)
            .filter(series -> currentId == null || !series.getId().equals(currentId))
            .ifPresent(series -> {
                throw BlogException.conflict("专栏 slug 已存在");
            });
    }

    private void ensurePublishable(Series series, List<SeriesChapter> chapters) {
        if (series.getStatus() == SeriesStatus.PUBLISHED) {
            ensureHasPublishedChapter(chapters);
        }
    }

    private void ensureHasPublishedChapter(List<SeriesChapter> chapters) {
        boolean hasPublishedChapter = chapters.stream()
            .anyMatch(chapter -> chapter.getPost().getStatus() == PostStatus.PUBLISHED);
        if (!hasPublishedChapter) {
            throw BlogException.badRequest("专栏至少需要一篇已发布文章才能发布");
        }
    }

    private void validateOrder(List<SeriesChapter> current, List<Long> postIds) {
        Set<Long> requested = new LinkedHashSet<>(postIds);
        Set<Long> existing = current.stream()
            .map(chapter -> chapter.getPost().getId())
            .collect(Collectors.toCollection(LinkedHashSet::new));
        if (requested.size() != postIds.size() || !requested.equals(existing)) {
            throw BlogException.badRequest("排序列表必须完整且不能包含重复文章");
        }
    }

    private void normalizeOrder(Long seriesId) {
        List<SeriesChapter> chapters = chapters(seriesId);
        for (int index = 0; index < chapters.size(); index++) {
            chapters.get(index).setSortOrder(index + 1);
        }
        chapterRepository.saveAll(chapters);
    }

    private void touch(Series series) {
        series.touch();
        seriesRepository.save(series);
    }

    private String trimToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }
}
