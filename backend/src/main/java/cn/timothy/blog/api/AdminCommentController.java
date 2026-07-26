package cn.timothy.blog.api;

import cn.timothy.blog.api.dto.AdminCommentResponse;
import cn.timothy.blog.service.CommentService;
import java.util.List;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/comments")
public class AdminCommentController {

    private final CommentService commentService;

    public AdminCommentController(CommentService commentService) {
        this.commentService = commentService;
    }

    @GetMapping
    List<AdminCommentResponse> comments(@RequestParam(required = false) String status) {
        return commentService.listAdmin(status);
    }

    @GetMapping("/{id}")
    AdminCommentResponse get(@PathVariable Long id) {
        return commentService.getAdmin(id);
    }

    @PostMapping("/{id}/approve")
    AdminCommentResponse approve(@PathVariable Long id) {
        return commentService.approve(id);
    }

    @PostMapping("/{id}/hide")
    AdminCommentResponse hide(@PathVariable Long id) {
        return commentService.hide(id);
    }

    @PostMapping("/{id}/reject")
    AdminCommentResponse reject(@PathVariable Long id) {
        return commentService.reject(id);
    }

    @DeleteMapping("/{id}")
    void delete(@PathVariable Long id) {
        commentService.delete(id);
    }
}
