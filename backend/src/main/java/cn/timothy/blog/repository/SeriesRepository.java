package cn.timothy.blog.repository;

import cn.timothy.blog.domain.Series;
import cn.timothy.blog.domain.SeriesStatus;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SeriesRepository extends JpaRepository<Series, Long> {

    Optional<Series> findBySlug(String slug);

    List<Series> findAllByOrderByUpdatedAtDesc();

    List<Series> findByStatusOrderByUpdatedAtDesc(SeriesStatus status);
}
