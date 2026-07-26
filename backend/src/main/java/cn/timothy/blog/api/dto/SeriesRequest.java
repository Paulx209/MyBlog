package cn.timothy.blog.api.dto;

import cn.timothy.blog.domain.SeriesProgressStatus;
import cn.timothy.blog.domain.SeriesStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SeriesRequest(
    @NotBlank @Size(max = 180) String title,
    @NotBlank @Size(max = 220) String slug,
    @Size(max = 2000) String description,
    @Size(max = 500) String coverUrl,
    SeriesStatus status,
    SeriesProgressStatus progressStatus
) {
}
