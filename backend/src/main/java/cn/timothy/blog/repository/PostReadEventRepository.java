package cn.timothy.blog.repository;

import cn.timothy.blog.domain.PostReadEvent;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PostReadEventRepository extends JpaRepository<PostReadEvent, Long> {

    long countByCountedTrueAndCreatedAtAfter(LocalDateTime since);

    @Query("select event.createdAt from PostReadEvent event "
        + "where event.counted = true and event.createdAt > :since order by event.createdAt asc")
    List<LocalDateTime> findCountedTimestampsAfter(@Param("since") LocalDateTime since);

    @Modifying
    @Query(value = """
        INSERT IGNORE INTO post_read_events
            (post_id, ip_address, user_agent, counted, dedupe_bucket, created_at)
        VALUES (:postId, :ipAddress, :userAgent, TRUE, :dedupeBucket, :createdAt)
        """, nativeQuery = true)
    int insertCountedIfAbsent(
        @Param("postId") Long postId,
        @Param("ipAddress") String ipAddress,
        @Param("userAgent") String userAgent,
        @Param("dedupeBucket") long dedupeBucket,
        @Param("createdAt") LocalDateTime createdAt
    );

    @Query("select event.id from PostReadEvent event "
        + "where event.createdAt < :cutoff order by event.id")
    List<Long> findIdsBefore(@Param("cutoff") LocalDateTime cutoff, Pageable pageable);
}
