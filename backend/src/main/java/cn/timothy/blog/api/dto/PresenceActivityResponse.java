package cn.timothy.blog.api.dto;

public record PresenceActivityResponse(
    String type,
    String label,
    String detail,
    boolean music,
    long durationMinutes,
    String artwork
) {
}
