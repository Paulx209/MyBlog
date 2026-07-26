package cn.timothy.blog.repository;

import cn.timothy.blog.domain.PresenceViewerHeartbeat;
import java.time.LocalDateTime;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PresenceViewerHeartbeatRepository extends JpaRepository<PresenceViewerHeartbeat, String> {

    long countByLastSeenAtAfter(LocalDateTime cutoff);

    void deleteByLastSeenAtBefore(LocalDateTime cutoff);
}
