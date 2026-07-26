package cn.timothy.blog.api;

import cn.timothy.blog.api.dto.ArchiveYearResponse;
import cn.timothy.blog.api.dto.CategoryResponse;
import cn.timothy.blog.api.dto.PostDetailResponse;
import cn.timothy.blog.api.dto.PostSummaryResponse;
import cn.timothy.blog.api.dto.SiteProfileResponse;
import cn.timothy.blog.api.dto.TagResponse;
import cn.timothy.blog.service.BlogQueryService;
import cn.timothy.blog.service.ReadEventService;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class PublicBlogController {

    private final BlogQueryService queryService;
    private final ReadEventService readEventService;
    private final ClientRequestInfo clientRequestInfo;

    public PublicBlogController(
        BlogQueryService queryService,
        ReadEventService readEventService,
        ClientRequestInfo clientRequestInfo
    ) {
        this.queryService = queryService;
        this.readEventService = readEventService;
        this.clientRequestInfo = clientRequestInfo;
    }

    @GetMapping("/posts")
    List<PostSummaryResponse> posts() {
        return queryService.listPublishedPosts();
    }

    @GetMapping("/posts/{slug}")
    PostDetailResponse post(@PathVariable String slug, HttpServletRequest request) {
        PostDetailResponse response = queryService.getPublishedPost(slug);
        readEventService.recordPublishedPostView(
            slug,
            clientRequestInfo.clientIp(request),
            request.getHeader("User-Agent")
        );
        return response;
    }

    @GetMapping("/archive")
    List<ArchiveYearResponse> archive() {
        return queryService.archive();
    }

    @GetMapping("/categories")
    List<CategoryResponse> categories() {
        return queryService.categories();
    }

    @GetMapping("/categories/{slug}/posts")
    List<PostSummaryResponse> categoryPosts(@PathVariable String slug) {
        return queryService.postsByCategory(slug);
    }

    @GetMapping("/tags")
    List<TagResponse> tags() {
        return queryService.tags();
    }

    @GetMapping("/tags/{slug}/posts")
    List<PostSummaryResponse> tagPosts(@PathVariable String slug) {
        return queryService.postsByTag(slug);
    }

    @GetMapping("/search")
    List<PostSummaryResponse> search(@RequestParam(name = "q", required = false) String query) {
        return queryService.searchPublishedPosts(query);
    }

    @GetMapping("/site-profile")
    SiteProfileResponse siteProfile() {
        return queryService.siteProfile();
    }
}
