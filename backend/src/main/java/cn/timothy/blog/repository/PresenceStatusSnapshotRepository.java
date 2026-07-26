package cn.timothy.blog.repository;

import cn.timothy.blog.domain.PresenceStatusSnapshot;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface PresenceStatusSnapshotRepository extends JpaRepository<PresenceStatusSnapshot, Long> {

    @EntityGraph(attributePaths = "activities")
    Optional<PresenceStatusSnapshot> findWithActivitiesById(Long id);
}
