package cn.timothy.blog.api.dto;

import cn.timothy.blog.domain.ChatConversationStatus;
import cn.timothy.blog.domain.ChatDeliveryMode;
import cn.timothy.blog.domain.ChatMessageSender;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.LocalDateTime;
import java.util.List;

public final class ChatDtos {

    private ChatDtos() {
    }

    public record ConversationCreateRequest(
        @NotBlank @Size(max = 2000) String content,
        @Size(max = 180) String relatedPostSlug
    ) {
    }

    public record MessageRequest(
        @NotBlank @Size(max = 2000) String content
    ) {
    }

    public record MessageResponse(
        Long id,
        ChatMessageSender sender,
        ChatDeliveryMode deliveryMode,
        String content,
        LocalDateTime readAt,
        LocalDateTime createdAt
    ) {
    }

    public record PublicConversationResponse(
        String code,
        ChatConversationStatus status,
        Long relatedPostId,
        String relatedPostTitle,
        String relatedPostSlug,
        List<MessageResponse> messages,
        long unreadAuthorMessages,
        LocalDateTime createdAt,
        LocalDateTime lastMessageAt
    ) {
    }

    public record AdminConversationSummaryResponse(
        Long id,
        String code,
        String visitorLabel,
        ChatConversationStatus status,
        Long relatedPostId,
        String relatedPostTitle,
        String relatedPostSlug,
        String lastMessagePreview,
        ChatMessageSender lastMessageSender,
        ChatDeliveryMode lastDeliveryMode,
        long unreadVisitorMessages,
        LocalDateTime createdAt,
        LocalDateTime lastMessageAt
    ) {
    }

    public record AdminConversationResponse(
        Long id,
        String code,
        String visitorLabel,
        ChatConversationStatus status,
        Long relatedPostId,
        String relatedPostTitle,
        String relatedPostSlug,
        List<MessageResponse> messages,
        long unreadVisitorMessages,
        LocalDateTime createdAt,
        LocalDateTime lastMessageAt
    ) {
    }

    public record EventResponse(
        Long conversationId,
        String conversationCode,
        LocalDateTime occurredAt
    ) {
    }
}
