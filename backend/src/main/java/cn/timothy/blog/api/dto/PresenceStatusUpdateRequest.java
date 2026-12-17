package cn.timothy.blog.api.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import java.util.List;

public record PresenceStatusUpdateRequest(
    @Valid @Size(max = 8) List<PresenceActivityRequest> activities,
    Boolean shareMusic
) {
}
