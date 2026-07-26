package cn.timothy.blog.api;

import cn.timothy.blog.api.dto.PostDetailResponse;
import cn.timothy.blog.api.dto.PostRequest;
import cn.timothy.blog.api.dto.PostSummaryResponse;
import cn.timothy.blog.service.BlogAdminService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/posts")
public class AdminPostController {

    private final BlogAdminService adminService;

    public AdminPostController(BlogAdminService adminService) {
        this.adminService = adminService;
    }

    @GetMapping
    List<PostSummaryResponse> posts() {
        return adminService.listPosts();
    }

    @PostMapping
    PostDetailResponse create(@Valid @RequestBody PostRequest request) {
        return adminService.createPost(request);
    }

    @GetMapping("/{id}")
    PostDetailResponse get(@PathVariable Long id) {
        return adminService.getPost(id);
    }

    @PutMapping("/{id}")
    PostDetailResponse update(@PathVariable Long id, @Valid @RequestBody PostRequest request) {
        return adminService.updatePost(id, request);
    }

    @DeleteMapping("/{id}")
    void delete(@PathVariable Long id) {
        adminService.deletePost(id);
    }

    @PostMapping("/{id}/publish")
    PostDetailResponse publish(@PathVariable Long id) {
        return adminService.publishPost(id);
    }

    @PostMapping("/{id}/unpublish")
    PostDetailResponse unpublish(@PathVariable Long id) {
        return adminService.unpublishPost(id);
    }
}
