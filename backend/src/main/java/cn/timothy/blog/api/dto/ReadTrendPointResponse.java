package cn.timothy.blog.api.dto;

public record ReadTrendPointResponse(
    String date,
    long reads
) {
}
