package cn.timothy.blog.api;

import cn.timothy.blog.api.dto.CommentRequest;
import cn.timothy.blog.api.dto.CommentSubmissionResponse;
import cn.timothy.blog.api.dto.PublicCommentResponse;
import cn.timothy.blog.service.CommentService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/posts/{slug}/comments")
public class PublicCommentController {

    private final CommentService commentService;
    private final ClientRequestInfo clientRequestInfo;

    public PublicCommentController(CommentService commentService, ClientRequestInfo clientRequestInfo) {
        this.commentService = commentService;
        this.clientRequestInfo = clientRequestInfo;
    }

    @GetMapping
    List<PublicCommentResponse> comments(@PathVariable String slug) {
        return commentService.listApproved(slug);
    }

    @PostMapping
    CommentSubmissionResponse submit(
        @PathVariable String slug,
        @Valid @RequestBody CommentRequest request,
        HttpServletRequest httpRequest
    ) {
        return commentService.submit(
            slug,
            request,
            clientRequestInfo.clientIp(httpRequest),
            httpRequest.getHeader("User-Agent")
        );
    }
}
