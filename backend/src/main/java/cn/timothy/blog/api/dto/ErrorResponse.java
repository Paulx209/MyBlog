package cn.timothy.blog.api.dto;

import java.time.LocalDateTime;

public record ErrorResponse(
    String code,
    String message,
    LocalDateTime time
) {
}
