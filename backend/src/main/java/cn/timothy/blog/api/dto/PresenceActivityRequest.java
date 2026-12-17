package cn.timothy.blog.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record PresenceActivityRequest(
    @NotBlank @Size(max = 48) String type,
    @Size(max = 160) String detail,
    @Size(max = 32768) String artwork
) {
}
