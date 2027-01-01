package cn.timothy.blog.api.dto;

import java.time.LocalDateTime;

public record ShortNoteResponse(Long id, String content, LocalDateTime publishedAt) {
}
