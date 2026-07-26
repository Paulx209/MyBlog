package cn.timothy.blog.service;

public record StoredFile(
    String originalFilename,
    String storedFilename,
    String storageKey,
    String publicUrl,
    String contentType,
    long size
) {
}
