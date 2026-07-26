package cn.timothy.blog.api.dto;

import cn.timothy.blog.domain.PostStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;

public record PostRequest(
    @NotBlank @Size(max = 180) String title,
    @NotBlank @Size(max = 220) String slug,
    @Size(max = 500) String summary,
    @NotBlank String contentMarkdown,
    @Size(max = 500) String coverUrl,
    PostStatus status,
    boolean commentsEnabled,
    Long categoryId,
    List<Long> tagIds
) {
}
