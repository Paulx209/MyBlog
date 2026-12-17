package cn.timothy.blog.repository;

/** Legacy projection retained for source/binary compatibility with external consumers. */
public record PostReadCount(
    Long postId,
    long readCount
) {
}
