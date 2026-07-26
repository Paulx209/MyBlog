package cn.timothy.blog.api.dto;

import java.util.List;

public record DashboardMetricsResponse(
    long totalPosts,
    long publishedPosts,
    long draftPosts,
    long totalReads,
    long todayReads,
    long totalComments,
    List<ReadTrendPointResponse> readTrend,
    List<HotPostResponse> hotPosts,
    List<ActivityLogResponse> activities
) {
}
