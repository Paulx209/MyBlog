package cn.timothy.blog.service;

import cn.timothy.blog.api.dto.ArchiveYearResponse;
import cn.timothy.blog.api.dto.CategoryResponse;
import cn.timothy.blog.api.dto.PostDetailResponse;
import cn.timothy.blog.api.dto.PostSummaryResponse;
import cn.timothy.blog.api.dto.SiteProfileResponse;
import cn.timothy.blog.api.dto.TagResponse;
import cn.timothy.blog.domain.Post;
import cn.timothy.blog.domain.PostStatus;
import cn.timothy.blog.repository.CategoryRepository;
import cn.timothy.blog.repository.PostRepository;
import cn.timothy.blog.repository.SiteProfileRepository;
import cn.timothy.blog.repository.TagRepository;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class BlogQueryService {

    private final PostRepository postRepository;
    private final CategoryRepository categoryRepository;
    private final TagRepository tagRepository;
    private final SiteProfileRepository siteProfileRepository;
    private final BlogMapper mapper;
    private final SeriesQueryService seriesQueryService;

    public BlogQueryService(
        PostRepository postRepository,
        CategoryRepository categoryRepository,
        TagRepository tagRepository,
        SiteProfileRepository siteProfileRepository,
        BlogMapper mapper,
        SeriesQueryService seriesQueryService
    ) {
        this.postRepository = postRepository;
        this.categoryRepository = categoryRepository;
        this.tagRepository = tagRepository;
        this.siteProfileRepository = siteProfileRepository;
        this.mapper = mapper;
        this.seriesQueryService = seriesQueryService;
    }

    @Transactional(readOnly = true)
    public List<PostSummaryResponse> listPublishedPosts() {
        return postRepository.findByStatusOrderByPublishedAtDesc(PostStatus.PUBLISHED).stream()
            .map(mapper::toPostSummary)
            .toList();
    }

    @Transactional(readOnly = true)
    public PostDetailResponse getPublishedPost(String slug) {
        Post post = postRepository.findWithCategoryAndTagsBySlug(slug)
            .filter(candidate -> candidate.getStatus() == PostStatus.PUBLISHED)
            .orElseThrow(() -> BlogException.notFound("文章不存在或未发布"));
        return mapper.toPostDetail(post, seriesQueryService.contextForPublishedPost(post.getId()));
    }

    @Transactional(readOnly = true)
    public List<ArchiveYearResponse> archive() {
        Map<Integer, List<PostSummaryResponse>> grouped = postRepository
            .findByStatusOrderByPublishedAtDesc(PostStatus.PUBLISHED)
            .stream()
            .collect(Collectors.groupingBy(
                post -> archiveTime(post).getYear(),
                () -> new TreeMap<Integer, List<PostSummaryResponse>>(Comparator.reverseOrder()),
                Collectors.mapping(mapper::toPostSummary, Collectors.toList())
            ));

        return grouped.entrySet().stream()
            .map(entry -> new ArchiveYearResponse(entry.getKey(), entry.getValue()))
            .toList();
    }

    @Transactional(readOnly = true)
    public List<CategoryResponse> categories() {
        return categoryRepository.findAllByOrderByNameAsc().stream()
            .map(mapper::toCategoryResponse)
            .toList();
    }

    @Transactional(readOnly = true)
    public List<PostSummaryResponse> postsByCategory(String slug) {
        categoryRepository.findBySlug(slug)
            .orElseThrow(() -> BlogException.notFound("分类不存在"));
        return postRepository.findPublishedByCategorySlug(slug).stream()
            .map(mapper::toPostSummary)
            .toList();
    }

    @Transactional(readOnly = true)
    public List<TagResponse> tags() {
        return tagRepository.findAllByOrderByNameAsc().stream()
            .map(mapper::toTagResponse)
            .toList();
    }

    @Transactional(readOnly = true)
    public List<PostSummaryResponse> postsByTag(String slug) {
        tagRepository.findBySlug(slug)
            .orElseThrow(() -> BlogException.notFound("标签不存在"));
        return postRepository.findPublishedByTagSlug(slug).stream()
            .map(mapper::toPostSummary)
            .toList();
    }

    @Transactional(readOnly = true)
    public List<PostSummaryResponse> searchPublishedPosts(String keyword) {
        String normalizedKeyword = normalizeKeyword(keyword);
        if (normalizedKeyword.isBlank()) {
            return List.of();
        }

        String pattern = "%" + normalizedKeyword + "%";
        return postRepository.searchPublished(pattern).stream()
            .sorted(searchComparator(normalizedKeyword))
            .map(mapper::toPostSummary)
            .toList();
    }

    @Transactional(readOnly = true)
    public SiteProfileResponse siteProfile() {
        return siteProfileRepository.findFirstByOrderByIdAsc()
            .map(mapper::toSiteProfileResponse)
            .orElseThrow(() -> BlogException.notFound("站点资料尚未配置"));
    }

    private LocalDateTime archiveTime(Post post) {
        if (post.getPublishedAt() != null) {
            return post.getPublishedAt();
        }
        if (post.getCreatedAt() != null) {
            return post.getCreatedAt();
        }
        return LocalDateTime.now();
    }

    private String normalizeKeyword(String keyword) {
        return keyword == null ? "" : keyword.trim().toLowerCase(Locale.ROOT);
    }

    private Comparator<Post> searchComparator(String keyword) {
        return Comparator
            .comparingInt((Post post) -> searchRank(post, keyword))
            .thenComparing(this::archiveTime, Comparator.reverseOrder())
            .thenComparing(Post::getId, Comparator.nullsLast(Comparator.reverseOrder()));
    }

    private int searchRank(Post post, String keyword) {
        if (containsKeyword(post.getTitle(), keyword)) {
            return 0;
        }
        if (
            containsKeyword(post.getSummary(), keyword)
                || (post.getCategory() != null && containsKeyword(post.getCategory().getName(), keyword))
                || post.getTags().stream().anyMatch(tag -> containsKeyword(tag.getName(), keyword))
        ) {
            return 1;
        }
        if (containsKeyword(post.getContentMarkdown(), keyword)) {
            return 2;
        }
        return 3;
    }

    private boolean containsKeyword(String value, String keyword) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(keyword);
    }
}
