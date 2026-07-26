package cn.timothy.blog.api.dto;

import cn.timothy.blog.domain.CommentStatus;
import java.time.LocalDateTime;

public record AdminCommentResponse(
    Long id,
    Long postId,
    String postTitle,
    String postSlug,
    Long parentId,
    String authorName,
    String authorEmail,
    String ipAddress,
    String ipDisplay,
    String userAgent,
    String content,
    CommentStatus status,
    String moderationVerdict,
    String moderationRiskLevel,
    String moderationReason,
    String moderationProvider,
    LocalDateTime moderatedAt,
    LocalDateTime createdAt,
    boolean manualOverride
) {
}
