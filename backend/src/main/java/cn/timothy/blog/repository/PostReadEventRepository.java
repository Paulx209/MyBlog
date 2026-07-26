package cn.timothy.blog.repository;

import cn.timothy.blog.domain.PostReadEvent;
import cn.timothy.blog.domain.PostStatus;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PostReadEventRepository extends JpaRepository<PostReadEvent, Long> {

    boolean existsByPostIdAndIpAddressAndCountedTrueAndCreatedAtAfter(Long postId, String ipAddress, LocalDateTime since);

    long countByCountedTrue();

    long countByCountedTrueAndCreatedAtAfter(LocalDateTime since);

    @Query("select event.createdAt from PostReadEvent event "
        + "where event.counted = true and event.createdAt > :since order by event.createdAt asc")
    List<LocalDateTime> findCountedTimestampsAfter(@Param("since") LocalDateTime since);

    @Query("select new cn.timothy.blog.repository.PostReadCount(event.post.id, count(event.id)) "
        + "from PostReadEvent event "
        + "where event.counted = true and event.post.status = :status "
        + "group by event.post.id "
        + "order by count(event.id) desc, max(event.post.publishedAt) desc")
    List<PostReadCount> findTopPostReadCounts(@Param("status") PostStatus status, Pageable pageable);

    @Modifying
    @Query("delete from PostReadEvent event where event.counted = false and event.createdAt < :cutoff")
    int deleteUncountedBefore(@Param("cutoff") LocalDateTime cutoff);
}
