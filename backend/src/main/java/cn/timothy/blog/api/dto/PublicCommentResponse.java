package cn.timothy.blog.api.dto;

import java.time.LocalDateTime;
import java.util.List;

public record PublicCommentResponse(
    Long id,
    Long parentId,
    String authorName,
    String content,
    String ipDisplay,
    LocalDateTime createdAt,
    List<PublicCommentResponse> replies
) {
}
