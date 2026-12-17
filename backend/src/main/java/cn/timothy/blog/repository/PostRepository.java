package cn.timothy.blog.repository;

import cn.timothy.blog.domain.Post;
import cn.timothy.blog.domain.PostStatus;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PostRepository extends JpaRepository<Post, Long> {

    boolean existsBySlug(String slug);

    @EntityGraph(attributePaths = "category")
    Optional<Post> findWithCategoryById(Long id);

    @EntityGraph(attributePaths = "category")
    Optional<Post> findWithCategoryBySlug(String slug);

    @EntityGraph(attributePaths = "category")
    List<Post> findAllByOrderByCreatedAtDesc();

    @EntityGraph(attributePaths = "category")
    List<Post> findByStatusOrderByPublishedAtDesc(PostStatus status);

    @EntityGraph(attributePaths = "category")
    @Query("""
        select p from Post p
        where not exists (
          select chapter.id from SeriesChapter chapter where chapter.post = p
        )
        order by p.createdAt desc
        """)
    List<Post> findAllUnassignedToSeries();

    @EntityGraph(attributePaths = "category")
    @Query("""
        select p from Post p
        where p.status = cn.timothy.blog.domain.PostStatus.PUBLISHED
          and p.category.slug = :slug
        order by p.publishedAt desc
        """)
    List<Post> findPublishedByCategorySlug(@Param("slug") String slug);

    @EntityGraph(attributePaths = "category")
    @Query("""
        select p from Post p
        left join p.category c
        where p.status = cn.timothy.blog.domain.PostStatus.PUBLISHED
          and (
            lower(p.title) like :keyword
            or lower(coalesce(p.summary, '')) like :keyword
            or lower(p.contentMarkdown) like :keyword
            or lower(coalesce(c.name, '')) like :keyword
          )
        """)
    List<Post> searchPublished(@Param("keyword") String keyword);

    long countByStatus(PostStatus status);

    long countByCategoryId(Long categoryId);

    @Modifying
    @Query("update Post post set post.readCount = post.readCount + 1 where post.id = :postId")
    int incrementReadCount(@Param("postId") Long postId);

    @Query("select coalesce(sum(post.readCount), 0) from Post post")
    long sumReadCounts();

    @Query("select post from Post post where post.status = :status "
        + "order by post.readCount desc, post.publishedAt desc")
    List<Post> findPopularByStatus(@Param("status") PostStatus status, org.springframework.data.domain.Pageable pageable);

    long countByCategoryIdAndStatus(Long categoryId, PostStatus status);
}
