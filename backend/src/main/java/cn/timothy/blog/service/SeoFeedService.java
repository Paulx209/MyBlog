package cn.timothy.blog.service;

import cn.timothy.blog.config.BlogSiteProperties;
import cn.timothy.blog.domain.Post;
import cn.timothy.blog.domain.PostStatus;
import cn.timothy.blog.domain.Series;
import cn.timothy.blog.domain.SeriesStatus;
import cn.timothy.blog.domain.SiteProfile;
import cn.timothy.blog.domain.Tag;
import cn.timothy.blog.repository.PostRepository;
import cn.timothy.blog.repository.SeriesRepository;
import cn.timothy.blog.repository.SiteProfileRepository;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.util.HtmlUtils;

@Service
public class SeoFeedService {

    private static final ZoneId SITE_ZONE = ZoneId.of("Asia/Shanghai");

    private final PostRepository postRepository;
    private final SeriesRepository seriesRepository;
    private final SiteProfileRepository siteProfileRepository;
    private final BlogSiteProperties siteProperties;

    public SeoFeedService(
        PostRepository postRepository,
        SeriesRepository seriesRepository,
        SiteProfileRepository siteProfileRepository,
        BlogSiteProperties siteProperties
    ) {
        this.postRepository = postRepository;
        this.seriesRepository = seriesRepository;
        this.siteProfileRepository = siteProfileRepository;
        this.siteProperties = siteProperties;
    }

    @Transactional(readOnly = true)
    public String rss() {
        SiteProfile profile = siteProfile();
        String siteTitle = firstText(
            profile.getSiteName(),
            profile.getDisplayName(),
            siteProperties.getDefaultSiteName()
        );
        String siteDescription = firstText(profile.getSlogan(), profile.getBio(), siteTitle);
        StringBuilder xml = new StringBuilder();
        xml.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
        xml.append("<rss version=\"2.0\"><channel>\n");
        element(xml, "title", siteTitle);
        element(xml, "link", url("/"));
        element(xml, "description", siteDescription);
        element(xml, "language", "zh-CN");
        element(xml, "lastBuildDate", rfcDate(LocalDateTime.now()));

        for (Post post : publishedPosts()) {
            xml.append("<item>\n");
            element(xml, "title", post.getTitle());
            element(xml, "link", url("/posts/" + post.getSlug()));
            element(xml, "guid", url("/posts/" + post.getSlug()));
            element(xml, "description", firstText(post.getSummary(), "阅读全文"));
            element(xml, "pubDate", rfcDate(feedTime(post)));
            if (post.getCategory() != null) {
                element(xml, "category", post.getCategory().getName());
            }
            for (Tag tag : post.getTags()) {
                element(xml, "category", tag.getName());
            }
            xml.append("</item>\n");
        }

        xml.append("</channel></rss>\n");
        return xml.toString();
    }

    @Transactional(readOnly = true)
    public String sitemap() {
        StringBuilder xml = new StringBuilder();
        xml.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
        xml.append("<urlset xmlns=\"http://www.sitemaps.org/schemas/sitemap/0.9\">\n");
        sitemapUrl(xml, "/", "daily");
        sitemapUrl(xml, "/series", "weekly");
        sitemapUrl(xml, "/explore", "weekly");
        sitemapUrl(xml, "/projects", "weekly");
        sitemapUrl(xml, "/about", "monthly");
        for (Series series : seriesRepository.findByStatusOrderByUpdatedAtDesc(SeriesStatus.PUBLISHED)) {
            sitemapUrl(xml, "/series/" + series.getSlug(), "weekly", series.getUpdatedAt());
        }
        for (Post post : publishedPosts()) {
            sitemapUrl(xml, "/posts/" + post.getSlug(), "weekly", feedTime(post));
        }
        xml.append("</urlset>\n");
        return xml.toString();
    }

    public String robots() {
        return """
            User-agent: *
            Allow: /
            Disallow: /admin
            Disallow: /api/admin
            Sitemap: %s
            """.formatted(url("/sitemap.xml"));
    }

    public String siteUrl() {
        String value = siteProperties.getSiteUrl();
        if (value == null || value.isBlank()) {
            return "http://localhost:5173";
        }
        return value.trim().replaceAll("/+$", "");
    }

    private List<Post> publishedPosts() {
        return postRepository.findByStatusOrderByPublishedAtDesc(PostStatus.PUBLISHED);
    }

    private SiteProfile siteProfile() {
        return siteProfileRepository.findFirstByOrderByIdAsc().orElseGet(() -> {
            SiteProfile profile = new SiteProfile();
            profile.setSiteName(siteProperties.getDefaultSiteName());
            profile.setDisplayName(siteProperties.getDefaultDisplayName());
            return profile;
        });
    }

    private void sitemapUrl(StringBuilder xml, String path, String changefreq) {
        sitemapUrl(xml, path, changefreq, null);
    }

    private void sitemapUrl(StringBuilder xml, String path, String changefreq, LocalDateTime lastModified) {
        xml.append("<url>");
        element(xml, "loc", url(path));
        if (lastModified != null) {
            element(xml, "lastmod", lastModified.toLocalDate().toString());
        }
        element(xml, "changefreq", changefreq);
        xml.append("</url>\n");
    }

    private String url(String path) {
        String normalizedPath = path.startsWith("/") ? path : "/" + path;
        return siteUrl() + normalizedPath;
    }

    private LocalDateTime feedTime(Post post) {
        if (post.getPublishedAt() != null) {
            return post.getPublishedAt();
        }
        if (post.getCreatedAt() != null) {
            return post.getCreatedAt();
        }
        return LocalDateTime.now();
    }

    private String rfcDate(LocalDateTime value) {
        ZonedDateTime zoned = value.atZone(SITE_ZONE);
        return DateTimeFormatter.RFC_1123_DATE_TIME.format(zoned);
    }

    private void element(StringBuilder xml, String name, String value) {
        xml.append("<").append(name).append(">");
        xml.append(escapeXml(value));
        xml.append("</").append(name).append(">\n");
    }

    /**
     * 必须指定 UTF-8：单参重载按 ISO-8859-1 处理，会把 —、…、· 等字符转成 HTML4 命名实体，
     * 而这些实体在 XML 中未定义，一处出现就会让整份 feed 无法解析。
     */
    private String escapeXml(String value) {
        return HtmlUtils.htmlEscape(value == null ? "" : value, StandardCharsets.UTF_8.name());
    }

    private String firstText(String... values) {
        for (String value : values) {
            if (value != null && !value.isBlank()) {
                return value;
            }
        }
        return "";
    }
}
