package cn.timothy.blog.api.dto;

public record UploadedFileResponse(
    Long id,
    String url,
    String originalFilename,
    String contentType,
    long size
) {
}
