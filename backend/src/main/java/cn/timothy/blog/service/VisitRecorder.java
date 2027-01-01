package cn.timothy.blog.service;

import cn.timothy.blog.api.dto.VisitReport;
import cn.timothy.blog.config.BlogAnalyticsProperties;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Locale;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class VisitRecorder {
    static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");
    private final JdbcTemplate db;
    private final VisitorLocation locations;
    private final Clock clock;
    private final BlogAnalyticsProperties properties;

    public VisitRecorder(JdbcTemplate db, VisitorLocation locations, Clock clock, BlogAnalyticsProperties properties) {
        this.db = db;
        this.locations = locations;
        this.clock = clock;
        this.properties = properties;
    }

    @Transactional
    public void record(VisitReport report, String ip, String agent) {
        LocalDateTime now = LocalDateTime.ofInstant(clock.instant(), ZONE);
        String visitor = report.visitor().toString();
        String view = report.view().toString();
        // Lock this browser's row before assigning a session, including simultaneous first tabs.
        db.update("""
            INSERT INTO analytics_visitors (visitor_key, first_seen, last_seen) VALUES (?,?,?)
            ON DUPLICATE KEY UPDATE visitor_key = visitor_key
            """, visitor, now, now);
        long id = db.queryForObject("SELECT id FROM analytics_visitors WHERE visitor_key=? FOR UPDATE",
            Long.class, visitor);
        var known = db.query("""
            SELECT started_at, revision FROM analytics_pages WHERE visitor_id=? AND view_key=?
            """, (rs, n) -> new Existing(rs.getTimestamp(1).toLocalDateTime(), rs.getInt(2)), id, view);
        String outbound = host(report.outbound());
        if (!known.isEmpty()) {
            Existing page = known.get(0);
            if (report.revision() <= page.revision()) return;
            long seconds = Math.min(report.seconds(), Math.max(0, Duration.between(page.start(), now).toSeconds() + 1));
            db.update("""
                UPDATE analytics_pages SET active_seconds=greatest(active_seconds,?), progress=greatest(progress,?),
                  visible=?, revision=?, last_seen=?, outbound_host=CASE WHEN ?='' THEN outbound_host ELSE ? END
                WHERE visitor_id=? AND view_key=?
                """, seconds, report.progress(), report.visible(), report.revision(), now, outbound, outbound, id, view);
        } else {
            var recent = db.query("""
                SELECT visit_key, referrer_host FROM analytics_pages
                WHERE visitor_id=? AND last_seen>? ORDER BY last_seen DESC, id DESC LIMIT 1
                """, (rs, n) -> new Session(rs.getString(1), rs.getString(2)), id, now.minusMinutes(30));
            Session session = recent.isEmpty()
                ? new Session(UUID.randomUUID().toString(), host(report.referrer())) : recent.get(0);
            var region = locations.resolve(ip);
            var client = VisitorClient.parse(agent);
            db.update("""
                INSERT INTO analytics_pages (visitor_id, view_key, visit_key, page_path, started_at, last_seen,
                    progress, revision, visible, client_ip, country, province, city, isp, device, os_name, browser,
                    screen_size, referrer_host, outbound_host)
                VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)
                """, id, view, session.key(), report.path(), now, now, report.progress(), report.revision(),
                report.visible(), ip, region.country(), region.province(), region.city(), region.isp(), client.device(),
                client.os(), client.browser(), report.screen() == null ? "" : report.screen(), session.source(), outbound);
        }
        db.update("UPDATE analytics_visitors SET last_seen=greatest(last_seen,?) WHERE id=?", now, id);
    }

    private static String host(String value) {
        return value == null ? "" : value.toLowerCase(Locale.ROOT);
    }

    @Scheduled(cron = "${blog.analytics.cleanup-cron:0 15 3 * * *}")
    public void cleanup() {
        LocalDateTime cutoff = LocalDateTime.ofInstant(clock.instant(), ZONE)
            .minusDays(Math.max(1, properties.getEventRetentionDays()));
        for (int i = 0; i < 20; i++) {
            if (db.update("DELETE FROM analytics_pages WHERE last_seen < ? LIMIT 1000", cutoff) < 1000) break;
        }
        db.update("""
            DELETE FROM analytics_visitors WHERE last_seen < ?
              AND NOT EXISTS (SELECT 1 FROM analytics_pages p WHERE p.visitor_id=analytics_visitors.id)
            """, cutoff);
    }

    private record Existing(LocalDateTime start, int revision) {}
    private record Session(String key, String source) {}
}
