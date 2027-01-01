package cn.timothy.blog.api.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public final class VisitorAnalytics {
    private VisitorAnalytics() {}

    public record Totals(long visitors, long visits, long views, long newcomers, long seconds) {}
    public record Day(LocalDate date, long visitors, long views) {}
    public record Hour(int weekday, int hour, long views, long visitors) {}
    public record Bucket(String name, long count) {}
    public record Article(String path, String title, long views, long visitors, long seconds, long completed) {}

    public record Overview(LocalDate from, LocalDate to, int retentionDays, boolean geoAvailable,
        Totals totals, long online, List<Day> trend, List<Hour> hours, List<Bucket> regions,
        List<Bucket> devices, List<Bucket> browsers, List<Bucket> sources, List<Bucket> entries,
        List<Bucket> exits, List<Bucket> outbound, List<Article> articles) {}

    public record Client(String ip, String country, String province, String city, String isp, String device,
        String os, String browser, String screen) {}
    public record Visit(long visitorId, LocalDateTime start, LocalDateTime lastSeen, long views,
        long seconds, long visits, String source, String path, String title, boolean online, Client client) {}
    public record Visits(List<Visit> items, long total, int page, int size) {}
    public record Step(long id, long session, LocalDateTime time, LocalDateTime lastSeen, String path,
        String title, long seconds, int progress, String source, String outbound, Client client) {}
    public record Detail(long visitorId, LocalDateTime firstSeen, LocalDateTime lastSeen,
        long visits, long views, long seconds, List<Step> steps, boolean more) {}
}
