package cn.timothy.blog.repository;

import cn.timothy.blog.domain.ChatMessage;
import cn.timothy.blog.domain.ChatMessageSender;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ChatMessageRepository extends JpaRepository<ChatMessage, Long> {

    List<ChatMessage> findByConversationIdOrderByCreatedAtAsc(Long conversationId);

    Optional<ChatMessage> findTopByConversationIdOrderByCreatedAtDesc(Long conversationId);

    long countByConversationIdAndSenderAndReadAtIsNull(Long conversationId, ChatMessageSender sender);

    long countByIpAddressAndSenderAndCreatedAtAfter(
        String ipAddress,
        ChatMessageSender sender,
        LocalDateTime createdAt
    );

    @Modifying(clearAutomatically = true)
    @Query("""
        update ChatMessage message
        set message.readAt = :readAt
        where message.conversation.id = :conversationId
          and message.sender = :sender
          and message.readAt is null
        """)
    int markRead(
        @Param("conversationId") Long conversationId,
        @Param("sender") ChatMessageSender sender,
        @Param("readAt") LocalDateTime readAt
    );
}
