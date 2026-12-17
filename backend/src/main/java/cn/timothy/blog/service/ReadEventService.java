package cn.timothy.blog.service;

import cn.timothy.blog.config.BlogAnalyticsProperties;
import cn.timothy.blog.domain.Post;
import cn.timothy.blog.domain.PostStatus;
import cn.timothy.blog.repository.PostReadEventRepository;
import cn.timothy.blog.repository.PostRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.stereotype.Service;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReadEventService {

    private static final Logger LOGGER = LoggerFactory.getLogger(ReadEventService.class);
    private static final ZoneId ANALYTICS_ZONE = ZoneId.of("Asia/Shanghai");
    private static final int CLEANUP_BATCH_SIZE = 1_000;
    private static final int MAX_CLEANUP_BATCHES = 20;

    private final PostRepository postRepository;
    private final PostReadEventRepository readEventRepository;
    private final BlogAnalyticsProperties properties;
    private final Clock clock;
    private final TransactionTemplate cleanupTransaction;

    public ReadEventService(
        PostRepository postRepository,
        PostReadEventRepository readEventRepository,
        BlogAnalyticsProperties properties,
        Clock clock,
        PlatformTransactionManager transactionManager
    ) {
        this.postRepository = postRepository;
        this.readEventRepository = readEventRepository;
        this.properties = properties;
        this.clock = clock;
        this.cleanupTransaction = new TransactionTemplate(transactionManager);
        this.cleanupTransaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    @Transactional
    public boolean recordPublishedPostView(String slug, String ipAddress, String userAgent) {
        Post post = postRepository.findWithCategoryAndTagsBySlug(slug)
            .filter(candidate -> candidate.getStatus() == PostStatus.PUBLISHED)
            .orElse(null);
        if (post == null) {
            return false;
        }

        String normalizedIp = trim(ipAddress, 64);
        if (normalizedIp.isBlank()) {
            normalizedIp = "unknown";
        }
        Instant currentInstant = clock.instant();
        LocalDateTime now = LocalDateTime.ofInstant(currentInstant, ANALYTICS_ZONE);
        long windowSeconds = Math.max(1, properties.getReadDedupeWindowMinutes()) * 60L;
        long dedupeBucket = currentInstant.getEpochSecond() / windowSeconds;
        int inserted = readEventRepository.insertCountedIfAbsent(
            post.getId(),
            normalizedIp,
            trim(userAgent, 500),
            dedupeBucket,
            now
        );
        if (inserted == 0) {
            return false;
        }
        if (postRepository.incrementReadCount(post.getId()) != 1) {
            throw new IllegalStateException("Failed to increment post read count for post " + post.getId());
        }
        return true;
    }

    @Scheduled(cron = "${blog.analytics.cleanup-cron:0 15 3 * * *}")
    public void cleanupExpiredReadEvents() {
        String taskId = UUID.randomUUID().toString();
        int retentionDays = Math.max(1, properties.getEventRetentionDays());
        LocalDateTime cutoff = LocalDateTime.ofInstant(clock.instant(), ANALYTICS_ZONE).minusDays(retentionDays);
        for (int batch = 0; batch < MAX_CLEANUP_BATCHES; batch++) {
            List<Long> ids;
            try {
                ids = cleanupTransaction.execute(status -> {
                    List<Long> batchIds = readEventRepository.findIdsBefore(
                        cutoff,
                        PageRequest.of(0, CLEANUP_BATCH_SIZE)
                    );
                    if (!batchIds.isEmpty()) {
                        readEventRepository.deleteAllByIdInBatch(batchIds);
                    }
                    return batchIds;
                });
            } catch (RuntimeException ex) {
                LOGGER.error(
                    "event=READ_EVENT_CLEANUP_FAILURE taskId={} batch={} exception={}",
                    taskId,
                    batch + 1,
                    ex.getClass().getSimpleName(),
                    ex
                );
                break;
            }
            if (ids == null) {
                break;
            }
            if (ids.isEmpty()) {
                break;
            }
            if (ids.size() < CLEANUP_BATCH_SIZE) {
                break;
            }
        }
    }

    private String trim(String value, int maxLength) {
        if (value == null) {
            return "";
        }
        String trimmed = value.trim();
        return trimmed.length() <= maxLength ? trimmed : trimmed.substring(0, maxLength);
    }
}
