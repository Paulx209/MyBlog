package cn.timothy.blog.api.dto;

import jakarta.validation.constraints.NotNull;

public record SeriesChapterRequest(
    @NotNull Long postId
) {
}
