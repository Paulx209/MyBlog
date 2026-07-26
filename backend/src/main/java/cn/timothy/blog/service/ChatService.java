package cn.timothy.blog.service;

import cn.timothy.blog.api.dto.ChatDtos.AdminConversationResponse;
import cn.timothy.blog.api.dto.ChatDtos.AdminConversationSummaryResponse;
import cn.timothy.blog.api.dto.ChatDtos.ConversationCreateRequest;
import cn.timothy.blog.api.dto.ChatDtos.EventResponse;
import cn.timothy.blog.api.dto.ChatDtos.MessageRequest;
import cn.timothy.blog.api.dto.ChatDtos.MessageResponse;
import cn.timothy.blog.api.dto.ChatDtos.PublicConversationResponse;
import cn.timothy.blog.config.BlogChatProperties;
import cn.timothy.blog.domain.ChatConversation;
import cn.timothy.blog.domain.ChatConversationStatus;
import cn.timothy.blog.domain.ChatDeliveryMode;
import cn.timothy.blog.domain.ChatMessage;
import cn.timothy.blog.domain.ChatMessageSender;
import cn.timothy.blog.domain.Post;
import cn.timothy.blog.domain.PostStatus;
import cn.timothy.blog.repository.ChatConversationRepository;
import cn.timothy.blog.repository.ChatMessageRepository;
import cn.timothy.blog.repository.PostRepository;
import java.io.IOException;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArraySet;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@Service
public class ChatService {

    private static final Logger LOGGER = LoggerFactory.getLogger(ChatService.class);
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final char[] CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789".toCharArray();
    private static final int CODE_LENGTH = 16;
    private static final long SSE_TIMEOUT_MILLIS = 30L * 60L * 1000L;

    private final ChatConversationRepository conversationRepository;
    private final ChatMessageRepository messageRepository;
    private final PostRepository postRepository;
    private final PresenceService presenceService;
    private final BlogChatProperties properties;
    private final ActivityLogService activityLogService;
    private final RateLimitGuard rateLimitGuard;
    private final TransactionTemplate transactionTemplate;
    private final Map<String, Set<SseEmitter>> publicEmitters = new ConcurrentHashMap<>();
    private final Map<String, Set<SseEmitter>> publicEmittersByIp = new ConcurrentHashMap<>();
    private final Set<SseEmitter> adminEmitters = new CopyOnWriteArraySet<>();
    private final Object emitterMonitor = new Object();

    public ChatService(
        ChatConversationRepository conversationRepository,
        ChatMessageRepository messageRepository,
        PostRepository postRepository,
        PresenceService presenceService,
        BlogChatProperties properties,
        ActivityLogService activityLogService,
        RateLimitGuard rateLimitGuard,
        PlatformTransactionManager transactionManager
    ) {
        this.conversationRepository = conversationRepository;
        this.messageRepository = messageRepository;
        this.postRepository = postRepository;
        this.presenceService = presenceService;
        this.properties = properties;
        this.activityLogService = activityLogService;
        this.rateLimitGuard = rateLimitGuard;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
    }

    public PublicConversationResponse create(
        ConversationCreateRequest request,
        String ipAddress
    ) {
        String normalizedIp = normalizeIp(ipAddress);
        return rateLimitGuard.execute("chat", normalizedIp, () -> Objects.requireNonNull(
            transactionTemplate.execute(status -> createInTransaction(request, normalizedIp))
        ));
    }

    private PublicConversationResponse createInTransaction(
        ConversationCreateRequest request,
        String normalizedIp
    ) {
        enforceRateLimit(normalizedIp);
        LocalDateTime now = LocalDateTime.now();

        ChatConversation conversation = new ChatConversation();
        conversation.setCode(generateCode());
        conversation.setStatus(ChatConversationStatus.OPEN);
        conversation.setRelatedPost(resolveRelatedPost(request.relatedPostSlug()));
        conversation.touch(now);
        ChatConversation savedConversation = conversationRepository.save(conversation);

        saveVisitorMessage(savedConversation, request.content(), normalizedIp, now);
        publishAfterCommit(savedConversation);
        return toPublicResponse(savedConversation);
    }

    @Transactional(readOnly = true)
    public PublicConversationResponse getPublic(String code) {
        return toPublicResponse(getByCode(code));
    }

    public PublicConversationResponse sendPublic(
        String code,
        MessageRequest request,
        String ipAddress
    ) {
        String normalizedIp = normalizeIp(ipAddress);
        return rateLimitGuard.execute("chat", normalizedIp, () -> Objects.requireNonNull(
            transactionTemplate.execute(status -> sendPublicInTransaction(code, request, normalizedIp))
        ));
    }

    private PublicConversationResponse sendPublicInTransaction(
        String code,
        MessageRequest request,
        String normalizedIp
    ) {
        enforceRateLimit(normalizedIp);
        ChatConversation conversation = getByCode(code);
        LocalDateTime now = LocalDateTime.now();
        if (conversation.getStatus() == ChatConversationStatus.CLOSED) {
            conversation.setStatus(ChatConversationStatus.OPEN);
        }
        conversation.touch(now);
        saveVisitorMessage(conversation, request.content(), normalizedIp, now);
        conversationRepository.save(conversation);
        publishAfterCommit(conversation);
        return toPublicResponse(conversation);
    }

    @Transactional
    public PublicConversationResponse markPublicRead(String code) {
        ChatConversation conversation = getByCode(code);
        messageRepository.markRead(conversation.getId(), ChatMessageSender.AUTHOR, LocalDateTime.now());
        return toPublicResponse(conversation);
    }

    @Transactional(readOnly = true)
    public List<AdminConversationSummaryResponse> listAdmin() {
        return conversationRepository.findAllByOrderByLastMessageAtDesc().stream()
            .map(this::toAdminSummary)
            .toList();
    }

    @Transactional(readOnly = true)
    public AdminConversationResponse getAdmin(Long id) {
        return toAdminResponse(getById(id));
    }

    @Transactional
    public AdminConversationResponse replyAdmin(Long id, MessageRequest request) {
        ChatConversation conversation = getById(id);
        LocalDateTime now = LocalDateTime.now();
        conversation.setStatus(ChatConversationStatus.OPEN);
        conversation.touch(now);

        ChatMessage message = new ChatMessage();
        message.setConversation(conversation);
        message.setSender(ChatMessageSender.AUTHOR);
        message.setDeliveryMode(ChatDeliveryMode.AUTHOR_REPLY);
        message.setContent(normalizeContent(request.content()));
        messageRepository.save(message);
        conversationRepository.save(conversation);

        activityLogService.record(
            "REPLY_CHAT",
            "CHAT",
            conversation.getId(),
            visitorLabel(conversation),
            "回复了访客会话"
        );
        publishAfterCommit(conversation);
        return toAdminResponse(conversation);
    }

    @Transactional
    public AdminConversationResponse markAdminRead(Long id) {
        ChatConversation conversation = getById(id);
        messageRepository.markRead(conversation.getId(), ChatMessageSender.VISITOR, LocalDateTime.now());
        return toAdminResponse(conversation);
    }

    @Transactional
    public AdminConversationResponse closeAdmin(Long id) {
        ChatConversation conversation = getById(id);
        conversation.setStatus(ChatConversationStatus.CLOSED);
        ChatConversation saved = conversationRepository.save(conversation);
        activityLogService.record(
            "CLOSE_CHAT",
            "CHAT",
            saved.getId(),
            visitorLabel(saved),
            "关闭了访客会话"
        );
        publishAfterCommit(saved);
        return toAdminResponse(saved);
    }

    @Transactional(readOnly = true)
    public SseEmitter publicEvents(String code, String ipAddress) {
        ChatConversation conversation = getByCode(code);
        String canonicalCode = conversation.getCode();
        String normalizedIp = normalizeIp(ipAddress);
        SseEmitter emitter;
        synchronized (emitterMonitor) {
            Set<SseEmitter> emitters = publicEmitters.computeIfAbsent(
                canonicalCode,
                ignored -> new CopyOnWriteArraySet<>()
            );
            Set<SseEmitter> emittersForIp = publicEmittersByIp.computeIfAbsent(
                normalizedIp,
                ignored -> new CopyOnWriteArraySet<>()
            );
            int totalConnections = publicEmitters.values().stream().mapToInt(Set::size).sum();
            if (emitters.size() >= Math.max(1, properties.getMaxSseConnectionsPerConversation())
                || emittersForIp.size() >= Math.max(1, properties.getMaxSseConnectionsPerIp())
                || totalConnections >= Math.max(1, properties.getMaxPublicSseConnections())) {
                throw BlogException.tooManyRequests("实时连接过多，请稍后重试");
            }
            emitter = new SseEmitter(SSE_TIMEOUT_MILLIS);
            emitters.add(emitter);
            emittersForIp.add(emitter);
        }
        registerCleanup(emitter, () -> removePublicEmitter(canonicalCode, normalizedIp, emitter));
        sendOne(emitter, "connected", new EventResponse(null, canonicalCode, LocalDateTime.now()), () -> {
            removePublicEmitter(canonicalCode, normalizedIp, emitter);
        });
        return emitter;
    }

    public SseEmitter adminEvents() {
        SseEmitter emitter;
        synchronized (emitterMonitor) {
            if (adminEmitters.size() >= Math.max(1, properties.getMaxAdminSseConnections())) {
                throw BlogException.tooManyRequests("管理端实时连接过多，请稍后重试");
            }
            emitter = new SseEmitter(SSE_TIMEOUT_MILLIS);
            adminEmitters.add(emitter);
        }
        registerCleanup(emitter, () -> adminEmitters.remove(emitter));
        sendOne(emitter, "connected", new EventResponse(null, null, LocalDateTime.now()), () -> {
            adminEmitters.remove(emitter);
        });
        return emitter;
    }

    private void saveVisitorMessage(
        ChatConversation conversation,
        String content,
        String ipAddress,
        LocalDateTime timestamp
    ) {
        boolean online = presenceService.getStatus().online();
        ChatMessage message = new ChatMessage();
        message.setConversation(conversation);
        message.setSender(ChatMessageSender.VISITOR);
        message.setDeliveryMode(online ? ChatDeliveryMode.LIVE : ChatDeliveryMode.LEAVE_MESSAGE);
        message.setContent(normalizeContent(content));
        message.setIpAddress(ipAddress);
        messageRepository.save(message);
        conversation.touch(timestamp);
    }

    private void enforceRateLimit(String ipAddress) {
        int minutes = Math.max(1, properties.getRateLimitMinutes());
        int maximum = Math.max(1, properties.getMaxMessagesPerWindow());
        long recent = messageRepository.countByIpAddressAndSenderAndCreatedAtAfter(
            ipAddress,
            ChatMessageSender.VISITOR,
            LocalDateTime.now().minusMinutes(minutes)
        );
        if (recent >= maximum) {
            throw BlogException.tooManyRequests("消息发送过于频繁，请稍后再试");
        }
    }

    private Post resolveRelatedPost(String slug) {
        String normalized = slug == null ? "" : slug.trim();
        if (normalized.isBlank()) {
            return null;
        }
        return postRepository.findWithCategoryAndTagsBySlug(normalized)
            .filter(post -> post.getStatus() == PostStatus.PUBLISHED)
            .orElseThrow(() -> BlogException.badRequest("关联文章不存在或未发布"));
    }

    private ChatConversation getByCode(String code) {
        return conversationRepository.findByCode(normalizeCode(code))
            .orElseThrow(() -> BlogException.notFound("会话码不存在或已失效"));
    }

    private ChatConversation getById(Long id) {
        return conversationRepository.findWithRelatedPostById(id)
            .orElseThrow(() -> BlogException.notFound("会话不存在"));
    }

    private String generateCode() {
        for (int attempt = 0; attempt < 20; attempt++) {
            StringBuilder value = new StringBuilder(CODE_LENGTH);
            for (int index = 0; index < CODE_LENGTH; index++) {
                value.append(CODE_ALPHABET[RANDOM.nextInt(CODE_ALPHABET.length)]);
            }
            String code = value.toString();
            if (!conversationRepository.existsByCode(code)) {
                return code;
            }
        }
        throw BlogException.conflict("暂时无法创建会话，请重试");
    }

    private String normalizeCode(String value) {
        String normalized = value == null
            ? ""
            : value.replace("-", "").replaceAll("\\s+", "").toUpperCase(Locale.ROOT);
        if (!normalized.matches("[ABCDEFGHJKLMNPQRSTUVWXYZ23456789]{16}")) {
            throw BlogException.notFound("会话码不存在或已失效");
        }
        return normalized;
    }

    private String normalizeContent(String value) {
        String normalized = value == null ? "" : value.trim();
        if (normalized.isBlank()) {
            throw BlogException.badRequest("消息内容不能为空");
        }
        if (normalized.length() > 2000) {
            throw BlogException.badRequest("消息内容不能超过 2000 个字符");
        }
        return normalized;
    }

    private String normalizeIp(String value) {
        String normalized = value == null || value.isBlank() ? "unknown" : value.trim();
        return normalized.length() <= 64 ? normalized : normalized.substring(0, 64);
    }

    private PublicConversationResponse toPublicResponse(ChatConversation conversation) {
        Post post = conversation.getRelatedPost();
        return new PublicConversationResponse(
            conversation.getCode(),
            conversation.getStatus(),
            post == null ? null : post.getId(),
            post == null ? null : post.getTitle(),
            post == null ? null : post.getSlug(),
            messages(conversation),
            messageRepository.countByConversationIdAndSenderAndReadAtIsNull(
                conversation.getId(),
                ChatMessageSender.AUTHOR
            ),
            conversation.getCreatedAt(),
            conversation.getLastMessageAt()
        );
    }

    private AdminConversationSummaryResponse toAdminSummary(ChatConversation conversation) {
        Optional<ChatMessage> latest = messageRepository.findTopByConversationIdOrderByCreatedAtDesc(conversation.getId());
        Post post = conversation.getRelatedPost();
        return new AdminConversationSummaryResponse(
            conversation.getId(),
            conversation.getCode(),
            visitorLabel(conversation),
            conversation.getStatus(),
            post == null ? null : post.getId(),
            post == null ? null : post.getTitle(),
            post == null ? null : post.getSlug(),
            latest.map(message -> preview(message.getContent())).orElse("暂无消息"),
            latest.map(ChatMessage::getSender).orElse(null),
            latest.map(ChatMessage::getDeliveryMode).orElse(null),
            messageRepository.countByConversationIdAndSenderAndReadAtIsNull(
                conversation.getId(),
                ChatMessageSender.VISITOR
            ),
            conversation.getCreatedAt(),
            conversation.getLastMessageAt()
        );
    }

    private AdminConversationResponse toAdminResponse(ChatConversation conversation) {
        Post post = conversation.getRelatedPost();
        return new AdminConversationResponse(
            conversation.getId(),
            conversation.getCode(),
            visitorLabel(conversation),
            conversation.getStatus(),
            post == null ? null : post.getId(),
            post == null ? null : post.getTitle(),
            post == null ? null : post.getSlug(),
            messages(conversation),
            messageRepository.countByConversationIdAndSenderAndReadAtIsNull(
                conversation.getId(),
                ChatMessageSender.VISITOR
            ),
            conversation.getCreatedAt(),
            conversation.getLastMessageAt()
        );
    }

    private List<MessageResponse> messages(ChatConversation conversation) {
        return messageRepository.findByConversationIdOrderByCreatedAtAsc(conversation.getId()).stream()
            .map(message -> new MessageResponse(
                message.getId(),
                message.getSender(),
                message.getDeliveryMode(),
                message.getContent(),
                message.getReadAt(),
                message.getCreatedAt()
            ))
            .toList();
    }

    private String visitorLabel(ChatConversation conversation) {
        return "匿名访客 · " + conversation.getCode().substring(0, 4);
    }

    private String preview(String content) {
        String normalized = content.replaceAll("\\s+", " ").trim();
        return normalized.length() <= 80 ? normalized : normalized.substring(0, 80) + "…";
    }

    private void publishAfterCommit(ChatConversation conversation) {
        Long conversationId = conversation.getId();
        String code = conversation.getCode();
        Runnable publish = () -> publishSafely(conversationId, code);
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    publish.run();
                }
            });
        } else {
            publish.run();
        }
    }

    private void publishSafely(Long conversationId, String code) {
        try {
            publishUpdate(conversationId, code);
        } catch (RuntimeException ex) {
            LOGGER.warn("Failed to publish chat update for conversation {}", conversationId, ex);
        }
    }

    private void publishUpdate(Long conversationId, String code) {
        LocalDateTime now = LocalDateTime.now();
        Set<SseEmitter> visitors = publicEmitters.getOrDefault(code, Set.of());
        sendAll(visitors, new EventResponse(null, code, now), () -> {
            if (visitors.isEmpty()) {
                publicEmitters.remove(code, visitors);
            }
        });
        sendAll(adminEmitters, new EventResponse(conversationId, null, now), () -> {
        });
    }

    private void sendAll(Set<SseEmitter> emitters, EventResponse event, Runnable afterSend) {
        for (SseEmitter emitter : emitters) {
            sendOne(emitter, "chat-update", event, () -> emitters.remove(emitter));
        }
        afterSend.run();
    }

    private void sendOne(SseEmitter emitter, String eventName, EventResponse event, Runnable onFailure) {
        try {
            emitter.send(SseEmitter.event().name(eventName).data(event));
        } catch (IOException | RuntimeException ex) {
            onFailure.run();
            completeSafely(emitter);
        }
    }

    private void registerCleanup(SseEmitter emitter, Runnable cleanup) {
        emitter.onCompletion(cleanup);
        emitter.onTimeout(() -> {
            cleanup.run();
            completeSafely(emitter);
        });
        emitter.onError(error -> cleanup.run());
    }

    private void completeSafely(SseEmitter emitter) {
        try {
            emitter.complete();
        } catch (RuntimeException ex) {
            LOGGER.debug("Ignoring SSE emitter completion failure", ex);
        }
    }

    private void removePublicEmitter(String code, String ipAddress, SseEmitter emitter) {
        synchronized (emitterMonitor) {
            removeEmitter(publicEmitters, code, emitter);
            removeEmitter(publicEmittersByIp, ipAddress, emitter);
        }
    }

    private void removeEmitter(Map<String, Set<SseEmitter>> emittersByKey, String key, SseEmitter emitter) {
        Set<SseEmitter> emitters = emittersByKey.get(key);
        if (emitters != null) {
            emitters.remove(emitter);
            if (emitters.isEmpty()) {
                emittersByKey.remove(key, emitters);
            }
        }
    }
}
