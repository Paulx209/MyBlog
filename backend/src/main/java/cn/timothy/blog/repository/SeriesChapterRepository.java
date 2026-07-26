package cn.timothy.blog.repository;

import cn.timothy.blog.domain.SeriesChapter;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SeriesChapterRepository extends JpaRepository<SeriesChapter, Long> {

    @EntityGraph(attributePaths = {"series", "post", "post.category", "post.tags"})
    List<SeriesChapter> findBySeriesIdOrderBySortOrderAscIdAsc(Long seriesId);

    @EntityGraph(attributePaths = {"series", "post", "post.category", "post.tags"})
    Optional<SeriesChapter> findByPostId(Long postId);

    @EntityGraph(attributePaths = {"series", "post", "post.category", "post.tags"})
    Optional<SeriesChapter> findBySeriesIdAndPostId(Long seriesId, Long postId);

    boolean existsByPostId(Long postId);

    @Query("select coalesce(max(chapter.sortOrder), 0) from SeriesChapter chapter where chapter.series.id = :seriesId")
    int findMaxSortOrderBySeriesId(@Param("seriesId") Long seriesId);

    void deleteBySeriesId(Long seriesId);

    void deleteByPostId(Long postId);
}
