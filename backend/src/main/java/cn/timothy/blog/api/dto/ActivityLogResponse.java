package cn.timothy.blog.api.dto;

import java.time.LocalDateTime;

public record ActivityLogResponse(
    Long id,
    String actionType,
    String targetType,
    Long targetId,
    String title,
    String summary,
    LocalDateTime createdAt
) {
}
