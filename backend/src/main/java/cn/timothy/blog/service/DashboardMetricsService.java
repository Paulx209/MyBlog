package cn.timothy.blog.service;

import cn.timothy.blog.api.dto.ActivityLogResponse;
import cn.timothy.blog.api.dto.DashboardMetricsResponse;
import cn.timothy.blog.api.dto.HotPostResponse;
import cn.timothy.blog.api.dto.ReadTrendPointResponse;
import cn.timothy.blog.domain.Post;
import cn.timothy.blog.domain.PostStatus;
import cn.timothy.blog.repository.CommentRepository;
import cn.timothy.blog.repository.PostReadEventRepository;
import cn.timothy.blog.repository.PostRepository;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.Clock;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DashboardMetricsService {

    private static final DateTimeFormatter TREND_DATE_FORMAT = DateTimeFormatter.ofPattern("MM-dd");
    private static final ZoneId ANALYTICS_ZONE = ZoneId.of("Asia/Shanghai");

    private final PostRepository postRepository;
    private final PostReadEventRepository readEventRepository;
    private final CommentRepository commentRepository;
    private final ActivityLogService activityLogService;
    private final Clock clock;

    public DashboardMetricsService(
        PostRepository postRepository,
        PostReadEventRepository readEventRepository,
        CommentRepository commentRepository,
        ActivityLogService activityLogService,
        Clock clock
    ) {
        this.postRepository = postRepository;
        this.readEventRepository = readEventRepository;
        this.commentRepository = commentRepository;
        this.activityLogService = activityLogService;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public DashboardMetricsResponse metrics() {
        LocalDate today = LocalDate.now(clock.withZone(ANALYTICS_ZONE));
        LocalDate firstTrendDay = today.minusDays(6);
        LocalDateTime trendStart = firstTrendDay.atStartOfDay();

        long publishedPosts = postRepository.countByStatus(PostStatus.PUBLISHED);
        long draftPosts = postRepository.countByStatus(PostStatus.DRAFT);
        long totalReads = postRepository.sumReadCounts();
        long todayReads = readEventRepository.countByCountedTrueAndCreatedAtAfter(today.atStartOfDay().minusNanos(1));

        return new DashboardMetricsResponse(
            postRepository.count(),
            publishedPosts,
            draftPosts,
            totalReads,
            todayReads,
            commentRepository.count(),
            readTrend(firstTrendDay, trendStart),
            hotPosts(),
            activityLogService.latest(8)
        );
    }

    private List<ReadTrendPointResponse> readTrend(LocalDate firstDay, LocalDateTime trendStart) {
        Map<LocalDate, Long> counts = new LinkedHashMap<>();
        for (int i = 0; i < 7; i++) {
            counts.put(firstDay.plusDays(i), 0L);
        }

        readEventRepository.findCountedTimestampsAfter(trendStart.minusNanos(1))
            .forEach(timestamp -> {
                LocalDate date = timestamp.toLocalDate();
                if (counts.containsKey(date)) {
                    counts.put(date, counts.get(date) + 1);
                }
            });

        return counts.entrySet().stream()
            .map(entry -> new ReadTrendPointResponse(TREND_DATE_FORMAT.format(entry.getKey()), entry.getValue()))
            .toList();
    }

    private List<HotPostResponse> hotPosts() {
        return postRepository.findPopularByStatus(PostStatus.PUBLISHED, PageRequest.of(0, 5)).stream()
            .map(post -> toHotPost(post, post.getReadCount()))
            .toList();
    }

    private HotPostResponse toHotPost(Post post, long readCount) {
        return new HotPostResponse(
            post.getId(),
            post.getTitle(),
            post.getSlug(),
            post.getStatus(),
            post.getPublishedAt(),
            readCount
        );
    }
}
