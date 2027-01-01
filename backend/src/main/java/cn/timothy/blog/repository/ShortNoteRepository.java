package cn.timothy.blog.repository;

import cn.timothy.blog.domain.ShortNote;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ShortNoteRepository extends JpaRepository<ShortNote, Long> {

    Slice<ShortNote> findByIdLessThanOrderByIdDesc(long before, Pageable pageable);
}
