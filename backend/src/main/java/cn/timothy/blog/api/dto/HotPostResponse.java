package cn.timothy.blog.api.dto;

import cn.timothy.blog.domain.PostStatus;
import java.time.LocalDateTime;

public record HotPostResponse(
    Long id,
    String title,
    String slug,
    PostStatus status,
    LocalDateTime publishedAt,
    long readCount
) {
}
