package cn.timothy.blog.service;

import cn.timothy.blog.api.dto.VisitorAnalytics.*;
import cn.timothy.blog.config.BlogAnalyticsProperties;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class VisitorAnalyticsService {
    private static final int SIZE = 20;
    private static final int STEPS = 60;
    private static final String RANGE = " p.started_at >= :start AND p.started_at < :end ";
    private static final String LIVE = " p.visible = true AND p.last_seen >= :live ";
    private static final String TITLE = """
        LEFT JOIN posts article ON p.page_path=concat('/posts/',article.slug) AND article.status='PUBLISHED'
        """;
    private final NamedParameterJdbcTemplate db;
    private final BlogAnalyticsProperties config;
    private final VisitorLocation locations;
    private final Clock clock;

    public VisitorAnalyticsService(NamedParameterJdbcTemplate db, BlogAnalyticsProperties config,
                                   VisitorLocation locations, Clock clock) {
        this.db = db;
        this.config = config;
        this.locations = locations;
        this.clock = clock;
    }

    private MapSqlParameterSource range(LocalDate from, LocalDate to) {
        LocalDateTime now = LocalDateTime.ofInstant(clock.instant(), VisitRecorder.ZONE);
        if (from == null || to == null || from.isAfter(to) || to.isAfter(now.toLocalDate())
            || from.isBefore(to.minusDays(89))) throw BlogException.badRequest("请选择不超过 90 天的有效日期范围");
        return new MapSqlParameterSource().addValue("start", from.atStartOfDay())
            .addValue("end", to.plusDays(1).atStartOfDay()).addValue("live", now.minusSeconds(65));
    }

    public Overview overview(LocalDate from, LocalDate to) {
        var args = range(from, to);
        Totals totals = db.queryForObject("""
            SELECT count(distinct p.visitor_id),count(distinct p.visit_key),count(*),
              count(distinct case when v.first_seen >= :start then v.id end), coalesce(sum(p.active_seconds),0)
            FROM analytics_pages p JOIN analytics_visitors v ON v.id=p.visitor_id WHERE
            """ + RANGE, args, (r, n) -> new Totals(r.getLong(1), r.getLong(2), r.getLong(3), r.getLong(4), r.getLong(5)));
        long online = db.queryForObject("SELECT count(distinct p.visitor_id) FROM analytics_pages p WHERE " + LIVE,
            args, Long.class);
        var trend = db.query("""
            SELECT cast(p.started_at as date), count(distinct p.visitor_id), count(*)
            FROM analytics_pages p WHERE
            """ + RANGE + " GROUP BY 1 ORDER BY 1", args,
            (r, n) -> new Day(r.getDate(1).toLocalDate(), r.getLong(2), r.getLong(3)));
        var hours = db.query("""
            SELECT dayofweek(p.started_at), hour(p.started_at), count(*), count(distinct p.visitor_id)
            FROM analytics_pages p WHERE
            """ + RANGE + " GROUP BY 1,2", args,
            (r, n) -> new Hour((r.getInt(1) + 5) % 7, r.getInt(2), r.getLong(3), r.getLong(4)));
        var articles = db.query("""
            SELECT p.page_path, article.title, count(*), count(distinct p.visitor_id),
                   sum(p.active_seconds),sum(case when progress >= 95 then 1 else 0 end)
            FROM analytics_pages p
            """ + TITLE + " WHERE " + RANGE + " AND p.page_path LIKE '/posts/%' AND article.id IS NOT NULL"
            + " GROUP BY p.page_path,article.title ORDER BY 3 DESC,1", args,
            (r,n) -> new Article(r.getString(1),r.getString(2),r.getLong(3),r.getLong(4),r.getLong(5),r.getLong(6)));
        return new Overview(from, to, config.getEventRetentionDays(), locations.available(), totals, online, trend, hours,
            buckets("coalesce(nullif(p.province,''),p.country)", args), buckets("p.device", args),
            buckets("p.browser", args), buckets("coalesce(nullif(p.referrer_host,''),'直接或未知')", args),
            boundaries(false, args), boundaries(true, args),
            db.query("SELECT outbound_host,count(*) FROM analytics_pages p WHERE " + RANGE
                + " AND outbound_host<>'' GROUP BY outbound_host ORDER BY 2 DESC,1 LIMIT 20", args,
                (r,n) -> new Bucket(r.getString(1),r.getLong(2))), articles);
    }

    // Expressions are internal constants. Each visit contributes once per dimension.
    private List<Bucket> buckets(String expression, MapSqlParameterSource args) {
        return db.query("SELECT " + expression + ",count(distinct p.visit_key) FROM analytics_pages p WHERE "
            + RANGE + " GROUP BY 1 ORDER BY 2 DESC,1 LIMIT 100", args,
            (r,n) -> new Bucket(r.getString(1),r.getLong(2)));
    }

    private List<Bucket> boundaries(boolean last, MapSqlParameterSource args) {
        String edge = last ? "max" : "min";
        return db.query("SELECT p.page_path,count(*) FROM analytics_pages p JOIN (SELECT " + edge
            + "(id) AS edge_id FROM analytics_pages p WHERE " + RANGE
            + " GROUP BY visit_key) e ON e.edge_id=p.id GROUP BY 1 ORDER BY 2 DESC,1 LIMIT 10",
            args, (r,n) -> new Bucket(r.getString(1),r.getLong(2)));
    }

    public Visits visits(LocalDate from, LocalDate to, int page, String search, String path, boolean live) {
        var args = range(from, to);
        if (page < 1 || page > 100000 || search.length() > 100 || path.length() > 300) {
            throw BlogException.badRequest("查询条件无效");
        }
        String filter = live ? LIVE : RANGE;
        if (!path.isEmpty()) {
            filter += " AND p.page_path=:path ";
            args.addValue("path", path);
        }
        if (search.matches("#[0-9]{1,18}")) {
            filter += " AND p.visitor_id=:id ";
            args.addValue("id", Long.parseLong(search.substring(1)));
        } else if (!search.isBlank()) {
            args.addValue("search", search.trim().toLowerCase(java.util.Locale.ROOT));
            filter += """
                 AND (cast(p.visitor_id as char(22))=:search OR locate(:search,lower(concat_ws(' ',
                   p.client_ip,p.country,p.province,p.city,p.isp,p.device,p.os_name,p.browser,p.referrer_host,
                   p.page_path,article.title)))>0)
                """;
        }
        String group = live ? "visitor_id" : "visit_key";
        String filtered = " FROM analytics_pages p " + (search.isBlank() ? "" : TITLE) + " WHERE " + filter;
        long count = db.queryForObject("SELECT count(distinct p." + group + ")" + filtered, args, Long.class);
        args.addValue("offset", (page - 1) * SIZE).addValue("size", SIZE);
        // Select the most recent matching page, but show totals for the whole visit.
        String sql = """
            SELECT p.*, article.title,
                (SELECT min(started_at) FROM analytics_pages a WHERE a.visit_key=p.visit_key) AS first_at,
                (SELECT count(*) FROM analytics_pages a WHERE a.visit_key=p.visit_key) AS views,
                (SELECT sum(active_seconds) FROM analytics_pages a WHERE a.visit_key=p.visit_key) AS duration,
                (SELECT count(distinct history.visit_key) FROM analytics_pages history
                 WHERE history.visitor_id=p.visitor_id) AS visits
            FROM (
              SELECT ranked.id FROM (
                SELECT p.id, p.last_seen,
                  row_number() over(partition by p.%s ORDER BY p.last_seen DESC,p.id DESC) AS rn
                  %s
              ) ranked WHERE rn=1 ORDER BY last_seen DESC, id DESC LIMIT :size OFFSET :offset
            ) s JOIN analytics_pages p ON p.id=s.id
            """.formatted(group, filtered) + TITLE + " ORDER BY p.last_seen DESC,p.id DESC";
        LocalDateTime cutoff = (LocalDateTime) args.getValue("live");
        List<Visit> items = db.query(sql, args, (r,n) -> new Visit(r.getLong("visitor_id"),
            time(r,"first_at"),time(r,"last_seen"),r.getLong("views"),r.getLong("duration"),r.getLong("visits"),
            r.getString("referrer_host"),r.getString("page_path"),r.getString("title"),
            r.getBoolean("visible") && !time(r,"last_seen").isBefore(cutoff), client(r, true)));
        return new Visits(items, count, page, SIZE);
    }

    public Detail detail(long visitorId, Long before) {
        var args = new MapSqlParameterSource("visitor",visitorId).addValue("before", before == null ? Long.MAX_VALUE : before);
        var steps = db.query("""
            SELECT p.*,article.title,
              (SELECT min(f.id) FROM analytics_pages f WHERE f.visit_key=p.visit_key) AS session_id
            FROM analytics_pages p
            """ + TITLE + " WHERE p.visitor_id=:visitor AND p.id<:before ORDER BY p.id DESC LIMIT " + (STEPS + 1),
            args, (r,n) -> new Step(r.getLong("id"), r.getLong("session_id"), time(r,"started_at"), time(r,"last_seen"),
                r.getString("page_path"),r.getString("title"),r.getLong("active_seconds"),r.getInt("progress"),
                r.getString("referrer_host"),r.getString("outbound_host"),client(r,false)));
        if (steps.isEmpty()) throw BlogException.notFound("找不到访客记录");
        return db.queryForObject("""
            SELECT min(started_at), max(last_seen), count(distinct visit_key), count(*), sum(active_seconds)
            FROM analytics_pages WHERE visitor_id=:visitor
            """, args, (r,n) -> new Detail(visitorId, r.getTimestamp(1).toLocalDateTime(),r.getTimestamp(2).toLocalDateTime(),
                r.getLong(3),r.getLong(4),r.getLong(5),steps.stream().limit(STEPS).toList(),steps.size()>STEPS));
    }

    private static LocalDateTime time(ResultSet r, String name) throws SQLException {
        return r.getTimestamp(name).toLocalDateTime();
    }

    private static Client client(ResultSet r, boolean mask) throws SQLException {
        String ip = r.getString("client_ip");
        if (mask) {
            int cut = ip.contains(":") ? ip.indexOf(':') : ip.lastIndexOf('.');
            ip = cut < 0 ? "…" : ip.substring(0,cut+1) + "*";
        }
        return new Client(ip, r.getString("country"), r.getString("province"), r.getString("city"),
            r.getString("isp"),r.getString("device"),r.getString("os_name"),r.getString("browser"),r.getString("screen_size"));
    }
}
