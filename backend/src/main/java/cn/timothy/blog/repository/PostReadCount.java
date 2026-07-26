package cn.timothy.blog.repository;

public record PostReadCount(
    Long postId,
    long readCount
) {
}
