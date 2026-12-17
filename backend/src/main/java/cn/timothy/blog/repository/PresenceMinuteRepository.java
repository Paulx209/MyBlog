package cn.timothy.blog.repository;

import cn.timothy.blog.domain.PresenceMinute;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface PresenceMinuteRepository extends JpaRepository<PresenceMinute, LocalDateTime> {
    List<PresenceMinute> findByObservedMinuteGreaterThanEqualAndObservedMinuteLessThanOrderByObservedMinute(
        LocalDateTime start, LocalDateTime end);

    @Modifying
    @Query("delete from PresenceMinute p where p.observedMinute < :cutoff")
    void deleteExpired(LocalDateTime cutoff);
}
