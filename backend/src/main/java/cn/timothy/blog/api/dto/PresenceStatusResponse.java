package cn.timothy.blog.api.dto;

import java.time.LocalDateTime;
import java.util.List;

public record PresenceStatusResponse(
    boolean online,
    LocalDateTime lastSeenAt,
    List<PresenceActivityResponse> activities,
    long viewerCount
) {
}
