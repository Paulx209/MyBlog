package cn.timothy.blog.repository;

import cn.timothy.blog.domain.ChatConversation;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ChatConversationRepository extends JpaRepository<ChatConversation, Long> {

    boolean existsByCode(String code);

    @EntityGraph(attributePaths = "relatedPost")
    Optional<ChatConversation> findByCode(String code);

    @EntityGraph(attributePaths = "relatedPost")
    List<ChatConversation> findAllByOrderByLastMessageAtDesc();

    @EntityGraph(attributePaths = "relatedPost")
    @Query("select conversation from ChatConversation conversation where conversation.id = :id")
    Optional<ChatConversation> findWithRelatedPostById(@Param("id") Long id);
}
