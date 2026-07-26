package cn.timothy.blog.api.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CommentRequest(
    Long parentId,
    @NotBlank @Size(max = 64) String authorName,
    @NotBlank @Email @Size(max = 160) String authorEmail,
    @NotBlank @Size(min = 2, max = 1000) String content
) {
}
