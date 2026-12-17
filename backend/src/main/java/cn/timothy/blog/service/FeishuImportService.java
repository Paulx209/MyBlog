package cn.timothy.blog.service;

import cn.timothy.blog.api.dto.FeishuImportPreviewResponse;
import cn.timothy.blog.api.dto.FeishuImportRequest;
import cn.timothy.blog.api.dto.FeishuImportWarning;
import cn.timothy.blog.api.dto.PostDetailResponse;
import cn.timothy.blog.api.dto.PostRequest;
import cn.timothy.blog.config.BlogFeishuProperties;
import cn.timothy.blog.domain.PostStatus;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

@Service
public class FeishuImportService {

    private static final Pattern FEISHU_DOC_URL_PATTERN =
            Pattern.compile("feishu\\.cn/(?:docx?|wiki)/([a-zA-Z0-9]+)");

    private final FeishuHtmlConverter htmlConverter;
    private final ImageMigrationService imageMigration;
    private final BlogAdminService blogAdminService;
    private final RestClient feishuClient;
    private final BlogFeishuProperties properties;

    public FeishuImportService(
            FeishuHtmlConverter htmlConverter,
            ImageMigrationService imageMigration,
            BlogAdminService blogAdminService,
            RestClient.Builder restClientBuilder,
            BlogFeishuProperties properties) {
        this.htmlConverter = htmlConverter;
        this.imageMigration = imageMigration;
        this.blogAdminService = blogAdminService;
        this.properties = properties;
        this.feishuClient = restClientBuilder
                .defaultHeader("User-Agent", "Mozilla/5.0 (compatible; BlogFeishuImporter/1.0)")
                .build();
    }

    public FeishuImportPreviewResponse previewImport(String feishuUrl) {
        String docId = extractDocId(feishuUrl);

        String html = fetchDocHtml(docId);

        FeishuHtmlConverter.ConversionResult conversion = htmlConverter.convert(html);

        ImageMigrationService.MigrationResult migration =
                imageMigration.migrateImages(conversion.imageUrls());

        String markdown = htmlConverter.replaceImagePlaceholders(
                conversion.markdown(), migration.cosUrls());

        String title = extractTitle(conversion.markdown());
        String slug = generateSlug(title);
        String summary = extractSummary(conversion.markdown());

        List<FeishuImportWarning> allWarnings =
                new java.util.ArrayList<>(conversion.warnings());
        allWarnings.addAll(migration.warnings());

        return new FeishuImportPreviewResponse(title, slug, summary, markdown, "", allWarnings);
    }

    public PostDetailResponse confirmImport(FeishuImportRequest request) {
        FeishuImportPreviewResponse preview = previewImport(request.feishuUrl());

        PostRequest postRequest = new PostRequest(
                preview.title(),
                preview.slug(),
                preview.summary(),
                preview.contentMarkdown(),
                preview.coverUrl(),
                PostStatus.DRAFT,
                true,
                request.categoryId()
        );

        return blogAdminService.createPost(postRequest);
    }

    String extractDocId(String url) {
        Matcher m = FEISHU_DOC_URL_PATTERN.matcher(url);
        if (!m.find()) {
            throw BlogException.badRequest("FEISHU_URL_INVALID", "飞书文档 URL 格式无效");
        }
        return m.group(1);
    }

    String fetchDocHtml(String docId) {
        String url = properties.getPublicDocEndpoint() + "/" + docId;
        try {
            return feishuClient.get()
                    .uri(url)
                    .retrieve()
                    .body(String.class);
        } catch (HttpClientErrorException e) {
            HttpStatusCode status = e.getStatusCode();
            if (status.value() == 404) {
                throw BlogException.badRequest("FEISHU_DOC_NOT_FOUND", "文档不存在或链接无效");
            }
            if (status.value() == 403) {
                throw BlogException.badRequest("FEISHU_DOC_ACCESS_DENIED", "文档无权访问，请确保是公开文档");
            }
            throw BlogException.badRequest("FEISHU_NETWORK_ERROR", "无法获取飞书文档: " + e.getMessage());
        } catch (Exception e) {
            throw BlogException.badRequest("FEISHU_NETWORK_ERROR", "无法连接到飞书服务器: " + e.getMessage());
        }
    }

    String extractTitle(String markdown) {
        // First line that looks like a heading or non-empty text
        for (String line : markdown.split("\n")) {
            String trimmed = line.trim();
            if (trimmed.isEmpty()) continue;
            if (trimmed.startsWith("#")) {
                return trimmed.replaceAll("^#+\\s*", "").trim();
            }
            return trimmed.length() > 180 ? trimmed.substring(0, 180) : trimmed;
        }
        return "未命名文章";
    }

    String generateSlug(String title) {
        String slug = title.toLowerCase(java.util.Locale.ROOT)
                .replaceAll("[^a-z0-9\\u4e00-\\u9fa5]", "-")
                .replaceAll("-+", "-")
                .replaceAll("^-|-$", "");
        if (slug.isEmpty()) slug = "untitled";
        return slug;
    }

    String extractSummary(String markdown) {
        StringBuilder sb = new StringBuilder();
        int paraCount = 0;
        for (String line : markdown.split("\n")) {
            String trimmed = line.trim();
            if (trimmed.isEmpty()) continue;
            if (trimmed.startsWith("#") || trimmed.startsWith("```")
                    || trimmed.startsWith("|") || trimmed.startsWith(">")) {
                continue;
            }
            sb.append(trimmed).append(" ");
            paraCount++;
            if (paraCount >= 2) break;
        }
        String summary = sb.toString().trim();
        return summary.length() > 500 ? summary.substring(0, 500) : summary;
    }
}
