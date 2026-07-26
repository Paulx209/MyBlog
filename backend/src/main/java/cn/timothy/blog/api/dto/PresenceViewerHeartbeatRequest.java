package cn.timothy.blog.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record PresenceViewerHeartbeatRequest(
    @NotBlank @Size(max = 96) String visitorId
) {
}
