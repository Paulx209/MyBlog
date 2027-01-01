package cn.timothy.blog.api.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public record VisitReport(
    @NotNull UUID visitor,
    @NotNull UUID view,
    @NotBlank @Size(max = 300)
    @Pattern(regexp = "/(?:archive|books|about|explore|notes|series|(?:posts|series)/[\\p{L}\\p{N}._~-]+)?") String path,
    @Min(0) @Max(1000000) int revision,
    @Min(0) @Max(86400) int seconds,
    @Min(0) @Max(100) int progress,
    boolean visible,
    @Size(max = 253) @Pattern(regexp = "[a-zA-Z0-9.-]*") String referrer,
    @Size(max = 253) @Pattern(regexp = "[a-zA-Z0-9.-]*") String outbound,
    @Pattern(regexp = "[0-9]{1,5}x[0-9]{1,5}") String screen
) {}
