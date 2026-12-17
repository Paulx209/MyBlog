package cn.timothy.blog.service;

import cn.timothy.blog.api.dto.CategoryRequest;
import cn.timothy.blog.api.dto.CategoryResponse;
import cn.timothy.blog.api.dto.PostDetailResponse;
import cn.timothy.blog.api.dto.PostRequest;
import cn.timothy.blog.api.dto.PostSummaryResponse;
import cn.timothy.blog.api.dto.SiteProfileRequest;
import cn.timothy.blog.api.dto.SiteProfileResponse;
import cn.timothy.blog.api.dto.TagRequest;
import cn.timothy.blog.api.dto.TagResponse;
import cn.timothy.blog.domain.Category;
import cn.timothy.blog.domain.Post;
import cn.timothy.blog.domain.PostStatus;
import cn.timothy.blog.domain.SiteProfile;
import cn.timothy.blog.domain.Tag;
import cn.timothy.blog.repository.CategoryRepository;
import cn.timothy.blog.repository.PostRepository;
import cn.timothy.blog.repository.SiteProfileRepository;
import cn.timothy.blog.repository.TagRepository;
import java.time.LocalDateTime;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class BlogAdminService {

    private final PostRepository postRepository;
    private final CategoryRepository categoryRepository;
    private final TagRepository tagRepository;
    private final SiteProfileRepository siteProfileRepository;
    private final BlogMapper mapper;
    private final ActivityLogService activityLogService;
    private final SeriesAdminService seriesAdminService;

    public BlogAdminService(
        PostRepository postRepository,
        CategoryRepository categoryRepository,
        TagRepository tagRepository,
        SiteProfileRepository siteProfileRepository,
        BlogMapper mapper,
        ActivityLogService activityLogService,
        SeriesAdminService seriesAdminService
    ) {
        this.postRepository = postRepository;
        this.categoryRepository = categoryRepository;
        this.tagRepository = tagRepository;
        this.siteProfileRepository = siteProfileRepository;
        this.mapper = mapper;
        this.activityLogService = activityLogService;
        this.seriesAdminService = seriesAdminService;
    }

    @Transactional(readOnly = true)
    public List<PostSummaryResponse> listPosts() {
        return postRepository.findAllByOrderByCreatedAtDesc().stream()
            .map(mapper::toPostSummary)
            .toList();
    }

    @Transactional(readOnly = true)
    public PostDetailResponse getPost(Long id) {
        return toAdminPostDetail(getPostWithRelations(id));
    }

    @Transactional
    public PostDetailResponse createPost(PostRequest request) {
        ensurePostSlugAvailable(request.slug(), null);
        Post post = new Post();
        applyPostRequest(post, request);
        Post saved = postRepository.save(post);
        activityLogService.record("CREATE_POST", "POST", saved.getId(), saved.getTitle(), "创建了文章");
        return toAdminPostDetail(saved);
    }

    @Transactional
    public PostDetailResponse updatePost(Long id, PostRequest request) {
        Post post = getPostWithRelations(id);
        ensurePostSlugAvailable(request.slug(), id);
        applyPostRequest(post, request);
        Post saved = postRepository.save(post);
        seriesAdminService.touchSeriesForPost(saved.getId());
        activityLogService.record("UPDATE_POST", "POST", saved.getId(), saved.getTitle(), "更新了文章");
        return toAdminPostDetail(saved);
    }

    @Transactional
    public void deletePost(Long id) {
        Post post = getPostWithRelations(id);
        seriesAdminService.detachPost(id);
        postRepository.delete(post);
        activityLogService.record("DELETE_POST", "POST", id, post.getTitle(), "删除了文章");
    }

    @Transactional
    public PostDetailResponse publishPost(Long id) {
        Post post = getPostWithRelations(id);
        post.setStatus(PostStatus.PUBLISHED);
        if (post.getPublishedAt() == null) {
            post.setPublishedAt(LocalDateTime.now());
        }
        Post saved = postRepository.save(post);
        seriesAdminService.touchSeriesForPost(saved.getId());
        activityLogService.record("PUBLISH_POST", "POST", saved.getId(), saved.getTitle(), "发布了文章");
        return toAdminPostDetail(saved);
    }

    @Transactional
    public PostDetailResponse unpublishPost(Long id) {
        Post post = getPostWithRelations(id);
        post.setStatus(PostStatus.DRAFT);
        Post saved = postRepository.save(post);
        seriesAdminService.touchSeriesForPost(saved.getId());
        activityLogService.record("UNPUBLISH_POST", "POST", saved.getId(), saved.getTitle(), "将文章转为草稿");
        return toAdminPostDetail(saved);
    }

    @Transactional(readOnly = true)
    public List<CategoryResponse> listCategories() {
        return categoryRepository.findAllByOrderByNameAsc().stream()
            .map(mapper::toCategoryResponse)
            .toList();
    }

    @Transactional
    public CategoryResponse createCategory(CategoryRequest request) {
        ensureCategoryAvailable(request.name(), request.slug(), null);
        Category category = new Category();
        applyCategoryRequest(category, request);
        return mapper.toCategoryResponse(categoryRepository.save(category));
    }

    @Transactional
    public CategoryResponse updateCategory(Long id, CategoryRequest request) {
        Category category = categoryRepository.findById(id)
            .orElseThrow(() -> BlogException.notFound("分类不存在"));
        ensureCategoryAvailable(request.name(), request.slug(), id);
        applyCategoryRequest(category, request);
        return mapper.toCategoryResponse(categoryRepository.save(category));
    }

    @Transactional
    public void deleteCategory(Long id) {
        if (!categoryRepository.existsById(id)) {
            throw BlogException.notFound("分类不存在");
        }
        if (postRepository.countByCategoryId(id) > 0) {
            throw BlogException.conflict("该分类仍被文章引用，不能删除");
        }
        try {
            categoryRepository.deleteById(id);
            categoryRepository.flush();
        } catch (DataIntegrityViolationException ex) {
            throw new BlogException(
                org.springframework.http.HttpStatus.CONFLICT,
                "CONFLICT",
                "该分类仍被文章引用，不能删除",
                ex
            );
        }
    }

    @Transactional(readOnly = true)
    public List<TagResponse> listTags() {
        return tagRepository.findAllByOrderByNameAsc().stream()
            .map(mapper::toTagResponse)
            .toList();
    }

    @Transactional
    public TagResponse createTag(TagRequest request) {
        ensureTagAvailable(request.name(), request.slug(), null);
        Tag tag = new Tag();
        applyTagRequest(tag, request);
        return mapper.toTagResponse(tagRepository.save(tag));
    }

    @Transactional
    public TagResponse updateTag(Long id, TagRequest request) {
        Tag tag = tagRepository.findById(id)
            .orElseThrow(() -> BlogException.notFound("标签不存在"));
        ensureTagAvailable(request.name(), request.slug(), id);
        applyTagRequest(tag, request);
        return mapper.toTagResponse(tagRepository.save(tag));
    }

    @Transactional
    public void deleteTag(Long id) {
        if (!tagRepository.existsById(id)) {
            throw BlogException.notFound("标签不存在");
        }
        tagRepository.deleteById(id);
    }

    @Transactional(readOnly = true)
    public SiteProfileResponse getSiteProfile() {
        return siteProfileRepository.findFirstByOrderByIdAsc()
            .map(mapper::toSiteProfileResponse)
            .orElseThrow(() -> BlogException.notFound("站点资料尚未配置"));
    }

    @Transactional
    public SiteProfileResponse updateSiteProfile(SiteProfileRequest request) {
        SiteProfile profile = siteProfileRepository.findFirstByOrderByIdAsc()
            .orElseGet(SiteProfile::new);
        profile.setSiteName(request.siteName());
        profile.setDisplayName(request.displayName());
        profile.setAvatarUrl(request.avatarUrl());
        profile.setBootCoverImageUrl(request.bootCoverImageUrl());
        profile.setSlogan(request.slogan());
        profile.setBio(request.bio());
        profile.setEmail(request.email());
        profile.setLocation(request.location());
        profile.setBlogSince(request.blogSince());
        profile.setGithubUrl(request.githubUrl());
        profile.setTwitterUrl(request.twitterUrl());
        profile.setRssUrl(request.rssUrl());
        return mapper.toSiteProfileResponse(siteProfileRepository.save(profile));
    }

    private Post getPostWithRelations(Long id) {
        return postRepository.findWithCategoryAndTagsById(id)
            .orElseThrow(() -> BlogException.notFound("文章不存在"));
    }

    private PostDetailResponse toAdminPostDetail(Post post) {
        return mapper.toPostDetail(post, seriesAdminService.contextForAdminPost(post.getId()));
    }

    private void applyPostRequest(Post post, PostRequest request) {
        PostStatus status = request.status() == null ? PostStatus.DRAFT : request.status();
        post.setTitle(request.title());
        post.setSlug(request.slug());
        post.setSummary(request.summary());
        post.setContentMarkdown(request.contentMarkdown());
        post.setCoverUrl(request.coverUrl());
        post.setStatus(status);
        post.setCommentsEnabled(request.commentsEnabled());
        if (status == PostStatus.PUBLISHED && post.getPublishedAt() == null) {
            post.setPublishedAt(LocalDateTime.now());
        }
        if (status == PostStatus.DRAFT) {
            post.setPublishedAt(null);
        }
        post.setCategory(resolveCategory(request.categoryId()));
        post.setTags(resolveTags(request.tagIds()));
    }

    private Category resolveCategory(Long categoryId) {
        if (categoryId == null) {
            return null;
        }
        return categoryRepository.findById(categoryId)
            .orElseThrow(() -> BlogException.badRequest("分类不存在"));
    }

    private Set<Tag> resolveTags(List<Long> tagIds) {
        if (tagIds == null || tagIds.isEmpty()) {
            return new LinkedHashSet<>();
        }
        List<Tag> tags = tagRepository.findAllById(tagIds);
        if (tags.size() != new LinkedHashSet<>(tagIds).size()) {
            throw BlogException.badRequest("部分标签不存在");
        }
        return new LinkedHashSet<>(tags);
    }

    private void applyCategoryRequest(Category category, CategoryRequest request) {
        category.setName(request.name());
        category.setSlug(request.slug());
        category.setIcon(request.icon());
        category.setDescription(request.description());
    }

    private void applyTagRequest(Tag tag, TagRequest request) {
        tag.setName(request.name());
        tag.setSlug(request.slug());
    }

    private void ensurePostSlugAvailable(String slug, Long currentId) {
        postRepository.findWithCategoryAndTagsBySlug(slug)
            .filter(post -> currentId == null || !post.getId().equals(currentId))
            .ifPresent(post -> {
                throw BlogException.conflict("文章 slug 已存在");
            });
    }

    private void ensureCategoryAvailable(String name, String slug, Long currentId) {
        categoryRepository.findByName(name)
            .filter(category -> currentId == null || !category.getId().equals(currentId))
            .ifPresent(category -> {
                throw BlogException.conflict("分类名称已存在");
            });
        categoryRepository.findBySlug(slug)
            .filter(category -> currentId == null || !category.getId().equals(currentId))
            .ifPresent(category -> {
                throw BlogException.conflict("分类 slug 已存在");
            });
    }

    private void ensureTagAvailable(String name, String slug, Long currentId) {
        tagRepository.findByName(name)
            .filter(tag -> currentId == null || !tag.getId().equals(currentId))
            .ifPresent(tag -> {
                throw BlogException.conflict("标签名称已存在");
            });
        tagRepository.findBySlug(slug)
            .filter(tag -> currentId == null || !tag.getId().equals(currentId))
            .ifPresent(tag -> {
                throw BlogException.conflict("标签 slug 已存在");
            });
    }
}
