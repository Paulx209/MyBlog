package cn.timothy.blog.service;

import cn.timothy.blog.api.dto.CategoryResponse;
import cn.timothy.blog.api.dto.PostDetailResponse;
import cn.timothy.blog.api.dto.PostSummaryResponse;
import cn.timothy.blog.api.dto.SiteProfileResponse;
import cn.timothy.blog.api.dto.TagResponse;
import cn.timothy.blog.domain.Category;
import cn.timothy.blog.domain.Post;
import cn.timothy.blog.domain.PostStatus;
import cn.timothy.blog.domain.SiteProfile;
import cn.timothy.blog.domain.Tag;
import cn.timothy.blog.repository.PostRepository;
import java.util.Comparator;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class BlogMapper {

    private final PostRepository postRepository;

    public BlogMapper(PostRepository postRepository) {
        this.postRepository = postRepository;
    }

    public CategoryResponse toCategoryResponse(Category category) {
        if (category == null) {
            return null;
        }
        long postCount = postRepository.countByCategoryIdAndStatus(category.getId(), PostStatus.PUBLISHED);
        return new CategoryResponse(
            category.getId(),
            category.getName(),
            category.getSlug(),
            category.getIcon(),
            category.getDescription(),
            postCount
        );
    }

    public TagResponse toTagResponse(Tag tag) {
        long postCount = postRepository.countPublishedByTagId(tag.getId());
        return new TagResponse(tag.getId(), tag.getName(), tag.getSlug(), postCount);
    }

    public PostSummaryResponse toPostSummary(Post post) {
        return new PostSummaryResponse(
            post.getId(),
            post.getTitle(),
            post.getSlug(),
            post.getSummary(),
            post.getCoverUrl(),
            post.getStatus(),
            post.getPublishedAt(),
            post.getCreatedAt(),
            post.getUpdatedAt(),
            toCategoryResponse(post.getCategory()),
            sortedTags(post)
        );
    }

    public PostDetailResponse toPostDetail(Post post) {
        return toPostDetail(post, null);
    }

    public PostDetailResponse toPostDetail(Post post, cn.timothy.blog.api.dto.SeriesContextResponse seriesContext) {
        return new PostDetailResponse(
            post.getId(),
            post.getTitle(),
            post.getSlug(),
            post.getSummary(),
            post.getContentMarkdown(),
            post.getCoverUrl(),
            post.getStatus(),
            post.isCommentsEnabled(),
            post.getPublishedAt(),
            post.getCreatedAt(),
            post.getUpdatedAt(),
            toCategoryResponse(post.getCategory()),
            sortedTags(post),
            seriesContext
        );
    }

    public SiteProfileResponse toSiteProfileResponse(SiteProfile profile) {
        String siteName = profile.getSiteName();
        if (siteName == null || siteName.isBlank()) {
            siteName = profile.getDisplayName();
        }
        return new SiteProfileResponse(
            profile.getId(),
            siteName,
            profile.getDisplayName(),
            profile.getAvatarUrl(),
            profile.getBootCoverImageUrl(),
            profile.getSlogan(),
            profile.getBio(),
            profile.getEmail(),
            profile.getLocation(),
            profile.getBlogSince(),
            profile.getGithubUrl(),
            profile.getTwitterUrl(),
            profile.getRssUrl()
        );
    }

    private List<TagResponse> sortedTags(Post post) {
        return post.getTags().stream()
            .sorted(Comparator.comparing(Tag::getName))
            .map(this::toTagResponse)
            .toList();
    }
}
