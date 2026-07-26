package cn.timothy.blog.repository;

import cn.timothy.blog.domain.Comment;
import cn.timothy.blog.domain.CommentStatus;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CommentRepository extends JpaRepository<Comment, Long> {

    @EntityGraph(attributePaths = {"post", "parent", "parent.post"})
    List<Comment> findByPostIdAndStatusOrderByCreatedAtAsc(Long postId, CommentStatus status);

    @EntityGraph(attributePaths = {"post", "parent", "parent.post"})
    List<Comment> findByStatusOrderByCreatedAtDesc(CommentStatus status);

    @EntityGraph(attributePaths = {"post", "parent", "parent.post"})
    List<Comment> findAllByOrderByCreatedAtDesc();

    @EntityGraph(attributePaths = {"post", "parent", "parent.post"})
    @Query("select c from Comment c where c.id = :id")
    java.util.Optional<Comment> findWithRelationsById(@Param("id") Long id);

    long countByStatus(CommentStatus status);

    long countByIpAddressAndCreatedAtAfter(String ipAddress, LocalDateTime since);
}
