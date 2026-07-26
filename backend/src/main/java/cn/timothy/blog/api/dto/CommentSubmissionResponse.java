package cn.timothy.blog.api.dto;

import cn.timothy.blog.domain.CommentStatus;

public record CommentSubmissionResponse(
    CommentStatus status,
    String message,
    PublicCommentResponse comment
) {
}
