package cn.timothy.blog.repository;

import cn.timothy.blog.domain.SiteProfile;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SiteProfileRepository extends JpaRepository<SiteProfile, Long> {

    Optional<SiteProfile> findFirstByOrderByIdAsc();
}
