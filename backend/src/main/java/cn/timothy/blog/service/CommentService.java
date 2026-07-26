package cn.timothy.blog.service;

import cn.timothy.blog.api.dto.AdminCommentResponse;
import cn.timothy.blog.api.dto.CommentRequest;
import cn.timothy.blog.api.dto.CommentSubmissionResponse;
import cn.timothy.blog.api.dto.PublicCommentResponse;
import cn.timothy.blog.config.BlogCommentProperties;
import cn.timothy.blog.domain.Comment;
import cn.timothy.blog.domain.CommentStatus;
import cn.timothy.blog.domain.Post;
import cn.timothy.blog.domain.PostStatus;
import cn.timothy.blog.repository.CommentRepository;
import cn.timothy.blog.repository.PostRepository;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class CommentService {

    private final CommentRepository commentRepository;
    private final PostRepository postRepository;
    private final CommentModerationService moderationService;
    private final BlogCommentProperties properties;
    private final ActivityLogService activityLogService;
    private final RateLimitGuard rateLimitGuard;
    private final TransactionTemplate transactionTemplate;
    private final TransactionTemplate readOnlyTransactionTemplate;

    public CommentService(
        CommentRepository commentRepository,
        PostRepository postRepository,
        CommentModerationService moderationService,
        BlogCommentProperties properties,
        ActivityLogService activityLogService,
        RateLimitGuard rateLimitGuard,
        PlatformTransactionManager transactionManager
    ) {
        this.commentRepository = commentRepository;
        this.postRepository = postRepository;
        this.moderationService = moderationService;
        this.properties = properties;
        this.activityLogService = activityLogService;
        this.rateLimitGuard = rateLimitGuard;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
        this.readOnlyTransactionTemplate = new TransactionTemplate(transactionManager);
        this.readOnlyTransactionTemplate.setReadOnly(true);
    }

    @Transactional(readOnly = true)
    public List<PublicCommentResponse> listApproved(String slug) {
        Post post = getPublishedPost(slug);
        if (!post.isCommentsEnabled()) {
            return List.of();
        }
        List<Comment> approved = commentRepository.findByPostIdAndStatusOrderByCreatedAtAsc(post.getId(), CommentStatus.APPROVED);
        Map<Long, Comment> topLevel = new LinkedHashMap<>();
        Map<Long, List<Comment>> replies = new LinkedHashMap<>();

        for (Comment comment : approved) {
            if (comment.getParent() == null) {
                topLevel.put(comment.getId(), comment);
            } else if (comment.getParent().getParent() == null) {
                replies.computeIfAbsent(comment.getParent().getId(), ignored -> new ArrayList<>()).add(comment);
            }
        }

        return topLevel.values().stream()
            .map(comment -> toPublicResponse(comment, replies.getOrDefault(comment.getId(), List.of())))
            .toList();
    }

    public CommentSubmissionResponse submit(String slug, CommentRequest request, String ipAddress, String userAgent) {
        String normalizedIp = trim(ipAddress, 64);
        validateSubmission(slug, request, normalizedIp);
        CommentModerationResult moderation = moderationService.moderate(request);

        return rateLimitGuard.execute("comment", normalizedIp, () -> Objects.requireNonNull(
            transactionTemplate.execute(status -> persistSubmission(
                slug,
                request,
                normalizedIp,
                ipAddress,
                userAgent,
                moderation
            ))
        ));
    }

    private void validateSubmission(String slug, CommentRequest request, String normalizedIp) {
        readOnlyTransactionTemplate.executeWithoutResult(status -> {
            Post post = getPublishedPost(slug);
            if (!post.isCommentsEnabled()) {
                throw BlogException.badRequest("该文章未开启评论");
            }
            enforceRateLimit(normalizedIp);
            resolveParent(post, request.parentId());
        });
    }

    private CommentSubmissionResponse persistSubmission(
        String slug,
        CommentRequest request,
        String normalizedIp,
        String originalIp,
        String userAgent,
        CommentModerationResult moderation
    ) {
        Post post = getPublishedPost(slug);
        if (!post.isCommentsEnabled()) {
            throw BlogException.badRequest("该文章未开启评论");
        }
        enforceRateLimit(normalizedIp);
        Comment parent = resolveParent(post, request.parentId());

        Comment comment = new Comment();
        comment.setPost(post);
        comment.setParent(parent);
        comment.setAuthorName(request.authorName().trim());
        comment.setAuthorEmail(request.authorEmail().trim());
        comment.setContent(request.content().trim());
        comment.setIpAddress(normalizedIp);
        comment.setIpDisplay(maskIp(originalIp));
        comment.setUserAgent(trim(userAgent, 500));

        applyModeration(comment, moderation);
        Comment saved = commentRepository.save(comment);

        PublicCommentResponse publicComment = saved.getStatus() == CommentStatus.APPROVED
            ? toPublicResponse(saved, List.of())
            : null;
        return new CommentSubmissionResponse(saved.getStatus(), submissionMessage(saved.getStatus()), publicComment);
    }

    private Comment resolveParent(Post post, Long parentId) {
        if (parentId == null) {
            return null;
        }
        Comment parent = getComment(parentId);
        if (!parent.getPost().getId().equals(post.getId()) || parent.getParent() != null) {
            throw BlogException.badRequest("只能回复当前文章的一层评论");
        }
        if (parent.getStatus() != CommentStatus.APPROVED) {
            throw BlogException.badRequest("只能回复已通过的评论");
        }
        return parent;
    }

    @Transactional(readOnly = true)
    public List<AdminCommentResponse> listAdmin(String status) {
        String normalized = status == null ? "" : status.trim();
        List<Comment> comments = normalized.isBlank()
            ? commentRepository.findAllByOrderByCreatedAtDesc()
            : commentRepository.findByStatusOrderByCreatedAtDesc(parseStatus(normalized));
        return comments.stream().map(this::toAdminResponse).toList();
    }

    @Transactional(readOnly = true)
    public AdminCommentResponse getAdmin(Long id) {
        return toAdminResponse(getCommentWithRelations(id));
    }

    @Transactional
    public AdminCommentResponse approve(Long id) {
        return manualStatus(id, CommentStatus.APPROVED);
    }

    @Transactional
    public AdminCommentResponse hide(Long id) {
        return manualStatus(id, CommentStatus.HIDDEN);
    }

    @Transactional
    public AdminCommentResponse reject(Long id) {
        return manualStatus(id, CommentStatus.REJECTED);
    }

    @Transactional
    public void delete(Long id) {
        Comment comment = getCommentWithRelations(id);
        commentRepository.delete(comment);
        activityLogService.record(
            "DELETE_COMMENT",
            "COMMENT",
            id,
            comment.getAuthorName(),
            "删除了《" + comment.getPost().getTitle() + "》下的评论"
        );
    }

    private Post getPublishedPost(String slug) {
        return postRepository.findWithCategoryAndTagsBySlug(slug)
            .filter(post -> post.getStatus() == PostStatus.PUBLISHED)
            .orElseThrow(() -> BlogException.notFound("文章不存在或未发布"));
    }

    private Comment getComment(Long id) {
        return commentRepository.findById(id)
            .orElseThrow(() -> BlogException.notFound("评论不存在"));
    }

    private Comment getCommentWithRelations(Long id) {
        return commentRepository.findWithRelationsById(id)
            .orElseThrow(() -> BlogException.notFound("评论不存在"));
    }

    private void enforceRateLimit(String ipAddress) {
        LocalDateTime since = LocalDateTime.now().minusMinutes(Math.max(1, properties.getRateLimitMinutes()));
        long recent = commentRepository.countByIpAddressAndCreatedAtAfter(ipAddress, since);
        if (recent >= Math.max(1, properties.getMaxSubmissionsPerWindow())) {
            throw BlogException.tooManyRequests("提交过于频繁，请稍后再试");
        }
    }

    private void applyModeration(Comment comment, CommentModerationResult moderation) {
        String verdict = moderation.verdict() == null ? "REVIEW" : moderation.verdict().toUpperCase(Locale.ROOT);
        CommentStatus status = switch (verdict) {
            case "APPROVED" -> CommentStatus.APPROVED;
            case "REJECTED" -> CommentStatus.REJECTED;
            default -> CommentStatus.PENDING;
        };
        comment.setStatus(status);
        comment.setModerationVerdict(verdict);
        comment.setModerationRiskLevel(moderation.riskLevel());
        comment.setModerationReason(moderation.reason());
        comment.setModerationProvider(moderation.provider());
        comment.setModeratedAt(LocalDateTime.now());
    }

    private AdminCommentResponse manualStatus(Long id, CommentStatus status) {
        Comment comment = getCommentWithRelations(id);
        comment.setStatus(status);
        comment.setManualOverride(true);
        Comment saved = commentRepository.save(comment);
        activityLogService.record(
            "COMMENT_" + status.name(),
            "COMMENT",
            saved.getId(),
            saved.getAuthorName(),
            "审核了《" + saved.getPost().getTitle() + "》下的评论"
        );
        return toAdminResponse(saved);
    }

    private CommentStatus parseStatus(String status) {
        try {
            return CommentStatus.valueOf(status.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw BlogException.badRequest("评论状态不合法");
        }
    }

    private PublicCommentResponse toPublicResponse(Comment comment, List<Comment> replies) {
        return new PublicCommentResponse(
            comment.getId(),
            comment.getParent() == null ? null : comment.getParent().getId(),
            comment.getAuthorName(),
            comment.getContent(),
            comment.getIpDisplay(),
            comment.getCreatedAt(),
            replies.stream()
                .map(reply -> toPublicResponse(reply, List.of()))
                .toList()
        );
    }

    private AdminCommentResponse toAdminResponse(Comment comment) {
        Post post = comment.getPost();
        return new AdminCommentResponse(
            comment.getId(),
            post.getId(),
            post.getTitle(),
            post.getSlug(),
            comment.getParent() == null ? null : comment.getParent().getId(),
            comment.getAuthorName(),
            comment.getAuthorEmail(),
            comment.getIpAddress(),
            comment.getIpDisplay(),
            comment.getUserAgent(),
            comment.getContent(),
            comment.getStatus(),
            comment.getModerationVerdict(),
            comment.getModerationRiskLevel(),
            comment.getModerationReason(),
            comment.getModerationProvider(),
            comment.getModeratedAt(),
            comment.getCreatedAt(),
            comment.isManualOverride()
        );
    }

    private String submissionMessage(CommentStatus status) {
        return switch (status) {
            case APPROVED -> "评论已发布";
            case REJECTED -> "评论未通过审核";
            case HIDDEN -> "评论已隐藏";
            case PENDING -> "评论已提交，等待审核";
        };
    }

    private String maskIp(String ipAddress) {
        if (ipAddress == null || ipAddress.isBlank()) {
            return "未知 IP";
        }
        String trimmed = ipAddress.trim();
        if (trimmed.contains(".")) {
            String[] parts = trimmed.split("\\.");
            if (parts.length == 4) {
                return parts[0] + "." + parts[1] + ".*.*";
            }
        }
        if (trimmed.contains(":")) {
            String[] parts = trimmed.split(":");
            if (parts.length >= 2) {
                return parts[0] + ":" + parts[1] + ":****";
            }
        }
        return "已脱敏 IP";
    }

    private String trim(String value, int maxLength) {
        if (value == null) {
            return "";
        }
        String trimmed = value.trim();
        return trimmed.length() <= maxLength ? trimmed : trimmed.substring(0, maxLength);
    }
}
