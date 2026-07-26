package cn.timothy.blog.service;

import cn.timothy.blog.config.BlogAnalyticsProperties;
import cn.timothy.blog.domain.Post;
import cn.timothy.blog.domain.PostReadEvent;
import cn.timothy.blog.domain.PostStatus;
import cn.timothy.blog.repository.PostReadEventRepository;
import cn.timothy.blog.repository.PostRepository;
import java.time.LocalDateTime;
import org.springframework.stereotype.Service;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReadEventService {

    private final PostRepository postRepository;
    private final PostReadEventRepository readEventRepository;
    private final BlogAnalyticsProperties properties;

    public ReadEventService(
        PostRepository postRepository,
        PostReadEventRepository readEventRepository,
        BlogAnalyticsProperties properties
    ) {
        this.postRepository = postRepository;
        this.readEventRepository = readEventRepository;
        this.properties = properties;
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
        LocalDateTime since = LocalDateTime.now()
            .minusMinutes(Math.max(1, properties.getReadDedupeWindowMinutes()));
        boolean duplicate = readEventRepository.existsByPostIdAndIpAddressAndCountedTrueAndCreatedAtAfter(
            post.getId(),
            normalizedIp,
            since
        );
        if (duplicate) {
            return false;
        }

        PostReadEvent event = new PostReadEvent();
        event.setPost(post);
        event.setIpAddress(normalizedIp);
        event.setUserAgent(trim(userAgent, 500));
        event.setCounted(true);
        readEventRepository.save(event);
        return true;
    }

    @Scheduled(cron = "${blog.analytics.cleanup-cron:0 15 3 * * *}")
    @Transactional
    public void cleanupLegacyDuplicateEvents() {
        int retentionDays = Math.max(1, properties.getDuplicateRetentionDays());
        readEventRepository.deleteUncountedBefore(LocalDateTime.now().minusDays(retentionDays));
    }

    private String trim(String value, int maxLength) {
        if (value == null) {
            return "";
        }
        String trimmed = value.trim();
        return trimmed.length() <= maxLength ? trimmed : trimmed.substring(0, maxLength);
    }
}
