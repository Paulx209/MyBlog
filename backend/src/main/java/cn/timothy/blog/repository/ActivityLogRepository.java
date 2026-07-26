package cn.timothy.blog.repository;

import cn.timothy.blog.domain.ActivityLog;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ActivityLogRepository extends JpaRepository<ActivityLog, Long> {

    List<ActivityLog> findByOrderByCreatedAtDesc(Pageable pageable);
}
