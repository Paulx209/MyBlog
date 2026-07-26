package cn.timothy.blog.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record TagRequest(
    @NotBlank @Size(max = 64) String name,
    @NotBlank @Size(max = 96) String slug
) {
}
