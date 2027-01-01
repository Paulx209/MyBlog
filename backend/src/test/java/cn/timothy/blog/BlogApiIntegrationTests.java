package cn.timothy.blog;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import cn.timothy.blog.config.BlogCommentProperties;
import cn.timothy.blog.config.BlogSiteProperties;
import cn.timothy.blog.service.ReadEventService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

@SpringBootTest
@AutoConfigureMockMvc
class BlogApiIntegrationTests {

    private static final String PRESENCE_REPORT_TOKEN_HEADER = "X-Presence-Token";
    private static final String PRESENCE_REPORT_TOKEN = "test-presence-token";
    private static final byte[] JPEG_IMAGE = new byte[] {
        (byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0x00, 0x10
    };

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private BlogCommentProperties commentProperties;

    @Autowired
    private BlogSiteProperties siteProperties;

    @Autowired
    private ReadEventService readEventService;

    @Autowired
    private RequestMappingHandlerMapping requestMappingHandlerMapping;

    @Test
    void healthChecksDatabaseAndUploadStorage() throws Exception {
        mockMvc.perform(get("/api/health"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("ok"))
            .andExpect(jsonPath("$.checks.database").value("up"))
            .andExpect(jsonPath("$.checks.storage").value("up"));
    }

    @Test
    void externalFeishuImportHasNoHandlersByDefault() {
        List<String> registeredPaths = requestMappingHandlerMapping.getHandlerMethods().keySet().stream()
            .flatMap(mapping -> mapping.getPatternValues().stream())
            .toList();
        org.assertj.core.api.Assertions.assertThat(registeredPaths)
            .doesNotContain("/api/admin/import/feishu/preview", "/api/admin/import/feishu/confirm");
    }

    @BeforeEach
    @AfterEach
    void cleanGeneratedPosts() {
        jdbcTemplate.update("""
            delete from series_chapters
            where series_id in (
                select id from series where slug like 'integration-series-%'
            ) or post_id in (
                select id from posts where slug like 'integration-post-%' or slug = 'anonymous-post'
            )
            """);
        jdbcTemplate.update("delete from series where slug like 'integration-series-%'");
        jdbcTemplate.update("delete from post_read_events");
        jdbcTemplate.update("delete from activity_logs");
        jdbcTemplate.update("delete from short_notes");
        jdbcTemplate.update("delete from comments where parent_id is not null");
        jdbcTemplate.update("delete from comments");
        jdbcTemplate.update("delete from posts where slug like 'integration-post-%' or slug = 'anonymous-post'");
        jdbcTemplate.update("delete from categories where slug like 'integration-category-%'");
        jdbcTemplate.update("delete from uploaded_files where original_filename like 'integration-%'");
        jdbcTemplate.update("delete from presence_minutes");
        jdbcTemplate.update("delete from presence_activities");
        jdbcTemplate.update("delete from presence_status_snapshot");
        jdbcTemplate.update("delete from presence_viewer_heartbeats");
        commentProperties.setRateLimitMinutes(10);
        commentProperties.setMaxSubmissionsPerWindow(5);
        commentProperties.getModeration().setMockVerdict("");
        siteProperties.setSiteUrl("http://localhost:5173");
    }

    @Test
    void adminApiRequiresAuthentication() throws Exception {
        mockMvc.perform(post("/api/admin/posts")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "title": "未登录文章",
                      "slug": "anonymous-post",
                      "contentMarkdown": "匿名写入不应成功"
                    }
                    """))
            .andExpect(status().isForbidden());
    }

    @Test
    void shortNotesArePublicOnlyAfterAdminPublication() throws Exception {
        String body = """
            {"content":"  一个想法\\n第二行 🌱  "}
            """;
        mockMvc.perform(get("/api/notes"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.items").isEmpty());
        mockMvc.perform(post("/api/admin/notes").with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(body))
            .andExpect(status().isForbidden());

        MockHttpSession session = loginAdmin();
        mockMvc.perform(post("/api/admin/notes").session(session)
                .contentType(MediaType.APPLICATION_JSON).content(body))
            .andExpect(status().isForbidden());
        MvcResult created = mockMvc.perform(post("/api/admin/notes").session(session).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(body))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.content").value("一个想法\n第二行 🌱"))
            .andExpect(jsonPath("$.publishedAt").isNotEmpty())
            .andReturn();
        String json = created.getResponse().getContentAsString();
        Integer id = com.jayway.jsonpath.JsonPath.read(json, "$.id");
        String publishedAt = com.jayway.jsonpath.JsonPath.read(json, "$.publishedAt");
        String path = "/api/admin/notes/" + id;
        mockMvc.perform(put(path).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(body))
            .andExpect(status().isForbidden());
        mockMvc.perform(delete(path).with(csrf())).andExpect(status().isForbidden());
        mockMvc.perform(put(path).session(session).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content("{\"content\":\"更新后的灵感\"}"))
            .andExpect(status().isOk());
        mockMvc.perform(get("/api/notes"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.items.length()").value(1))
            .andExpect(jsonPath("$.items[0].content").value("更新后的灵感"))
            .andExpect(jsonPath("$.items[0].publishedAt").value(publishedAt));
        mockMvc.perform(delete(path).session(session).with(csrf())).andExpect(status().isOk());
        mockMvc.perform(get("/api/notes")).andExpect(jsonPath("$.items").isEmpty());
        mockMvc.perform(put(path).session(session).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(body))
            .andExpect(status().isNotFound());
        mockMvc.perform(delete(path).session(session).with(csrf())).andExpect(status().isNotFound());
    }

    @Test
    void shortNotesCountUnicodeCodePointsAndRejectBlankContent() throws Exception {
        MockHttpSession session = loginAdmin();
        String limit = "🌱".repeat(500);
        for (String invalid : List.of("  　 ", limit + "字")) {
            mockMvc.perform(post("/api/admin/notes").session(session).with(csrf())
                    .contentType(MediaType.APPLICATION_JSON).content("{\"content\":\"" + invalid + "\"}"))
                .andExpect(status().isBadRequest());
        }
        mockMvc.perform(post("/api/admin/notes").session(session).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content("{\"content\":\"" + limit + "\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.content").value(limit));
    }

    @Test
    void shortNoteCursorKeepsOlderEntriesStableAcrossNewPublications() throws Exception {
        for (int i = 1; i <= 21; i++) {
            jdbcTemplate.update("insert into short_notes(content, published_at) values (?, current_timestamp)", "n" + i);
        }
        MvcResult first = mockMvc.perform(get("/api/notes"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.hasMore").value(true))
            .andExpect(jsonPath("$.items.length()").value(20))
            .andExpect(jsonPath("$.items[0].content").value("n21"))
            .andExpect(jsonPath("$.items[19].content").value("n2"))
            .andReturn();
        Integer cursor = com.jayway.jsonpath.JsonPath.read(first.getResponse().getContentAsString(), "$.items[19].id");
        jdbcTemplate.update("insert into short_notes(content, published_at) values ('new', current_timestamp)");
        mockMvc.perform(get("/api/notes").param("before", cursor.toString()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.hasMore").value(false))
            .andExpect(jsonPath("$.items.length()").value(1))
            .andExpect(jsonPath("$.items[0].content").value("n1"));
        mockMvc.perform(get("/api/notes").param("before", "bad")).andExpect(status().isBadRequest());
    }

    @Test
    void removedTagRoutesHaveNoHandlers() {
        List<String> registeredPaths = requestMappingHandlerMapping.getHandlerMethods().keySet().stream()
            .flatMap(mapping -> mapping.getPatternValues().stream())
            .toList();

        org.assertj.core.api.Assertions.assertThat(registeredPaths)
            .doesNotContain(
                "/api/tags",
                "/api/tags/{slug}/posts",
                "/api/admin/tags",
                "/api/admin/tags/{id}"
            );
    }

    @Test
    void siteProfileSeparatesSiteAndAuthorNamesAndAllowsEmptySlogan() throws Exception {
        MockHttpSession session = loginAdmin();

        mockMvc.perform(put("/api/admin/site-profile")
                .session(session)
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "siteName": "/home/etge",
                      "displayName": "Sonicge",
                      "avatarUrl": "https://avatars.githubusercontent.com/u/163737429?v=4",
                      "bootCoverImageUrl": "/uploads/images/boot-cover.webp",
                      "slogan": "",
                      "bio": "梦想是成为一名程序员",
                      "email": "geentao05@gmail.com",
                      "location": "北京",
                      "blogSince": "2026-06-01",
                      "githubUrl": "https://github.com/Paulx209",
                      "twitterUrl": "",
                      "rssUrl": "/rss.xml"
                    }
                    """))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.siteName").value("/home/etge"))
            .andExpect(jsonPath("$.displayName").value("Sonicge"))
            .andExpect(jsonPath("$.bootCoverImageUrl").value("/uploads/images/boot-cover.webp"))
            .andExpect(jsonPath("$.slogan").value(""));

        mockMvc.perform(get("/api/site-profile"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.siteName").value("/home/etge"))
            .andExpect(jsonPath("$.displayName").value("Sonicge"))
            .andExpect(jsonPath("$.bootCoverImageUrl").value("/uploads/images/boot-cover.webp"))
            .andExpect(jsonPath("$.bio").value("梦想是成为一名程序员"));

        mockMvc.perform(get("/rss.xml"))
            .andExpect(status().isOk())
            .andExpect(content().string(org.hamcrest.Matchers.containsString("<title>/home/etge</title>")));
    }

    @Test
    void adminCanCreatePublishAndExposePost() throws Exception {
        MockHttpSession session = loginAdmin();
        String slug = "integration-post-" + System.currentTimeMillis();

        MvcResult created = mockMvc.perform(post("/api/admin/posts")
                .session(session)
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "title": "集成测试文章",
                      "slug": "%s",
                      "summary": "这是一篇测试文章",
                      "contentMarkdown": "# 标题\\n\\n正文内容",
                      "status": "DRAFT"
                    }
                    """.formatted(slug)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("DRAFT"))
            .andExpect(jsonPath("$.tags").doesNotExist())
            .andReturn();

        mockMvc.perform(get("/api/posts/" + slug))
            .andExpect(status().isNotFound());

        String createdId = com.jayway.jsonpath.JsonPath
            .read(created.getResponse().getContentAsString(), "$.id")
            .toString();

        mockMvc.perform(post("/api/admin/posts/" + createdId + "/publish")
                .session(session)
                .with(csrf()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("PUBLISHED"));

        mockMvc.perform(get("/api/posts/" + slug))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.slug").value(slug))
            .andExpect(jsonPath("$.tags").doesNotExist())
            .andExpect(jsonPath("$.contentMarkdown").value("# 标题\n\n正文内容"));
    }

    @Test
    void seriesLifecycleKeepsPublishedArticleIndependent() throws Exception {
        MockHttpSession session = loginAdmin();
        String suffix = String.valueOf(System.currentTimeMillis());
        String publishedSlug = "integration-post-series-public-" + suffix;
        String draftSlug = "integration-post-series-draft-" + suffix;
        String seriesSlug = "integration-series-lifecycle-" + suffix;
        long publishedId = createPost(
            session,
            publishedSlug,
            "公开章节",
            "公开章节摘要",
            "公开正文",
            "PUBLISHED",
            null
        );
        long draftId = createPost(
            session,
            draftSlug,
            "草稿章节",
            "草稿章节摘要",
            "草稿正文",
            "DRAFT",
            null
        );
        long seriesId = createSeries(session, seriesSlug, "生命周期专栏");

        addSeriesChapter(session, seriesId, publishedId);
        addSeriesChapter(session, seriesId, draftId);

        mockMvc.perform(get("/api/posts/" + publishedSlug))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.seriesContext").value(org.hamcrest.Matchers.nullValue()));
        mockMvc.perform(get("/api/series/" + seriesSlug))
            .andExpect(status().isNotFound());

        mockMvc.perform(put("/api/admin/series/" + seriesId + "/chapters/order")
                .session(session)
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"postIds": [%d, %d]}
                    """.formatted(draftId, publishedId)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.chapters[0].post.slug").value(draftSlug))
            .andExpect(jsonPath("$.chapters[1].post.slug").value(publishedSlug));

        mockMvc.perform(post("/api/admin/series/" + seriesId + "/publish")
                .session(session)
                .with(csrf()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("PUBLISHED"));

        mockMvc.perform(get("/api/series/" + seriesSlug))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.chapterCount").value(1))
            .andExpect(jsonPath("$.chapters[0].number").value(1))
            .andExpect(jsonPath("$.chapters[0].post.slug").value(publishedSlug))
            .andExpect(jsonPath("$.chapters[*].post.slug").value(
                org.hamcrest.Matchers.not(org.hamcrest.Matchers.hasItem(draftSlug))
            ));

        mockMvc.perform(get("/api/posts/" + publishedSlug))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.seriesContext.slug").value(seriesSlug))
            .andExpect(jsonPath("$.seriesContext.currentChapterNumber").value(1));

        mockMvc.perform(post("/api/admin/series/" + seriesId + "/unpublish")
                .session(session)
                .with(csrf()))
            .andExpect(status().isOk());
        mockMvc.perform(get("/api/posts/" + publishedSlug))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.seriesContext").value(org.hamcrest.Matchers.nullValue()));

        mockMvc.perform(delete("/api/admin/series/" + seriesId)
                .session(session)
                .with(csrf()))
            .andExpect(status().isOk());
        mockMvc.perform(get("/api/posts/" + publishedSlug))
            .andExpect(status().isOk());
    }

    @Test
    void publicSeriesNavigationSkipsDraftChaptersAndRejectsDuplicateMembership() throws Exception {
        MockHttpSession session = loginAdmin();
        String suffix = String.valueOf(System.currentTimeMillis());
        String firstSlug = "integration-post-series-first-" + suffix;
        String hiddenSlug = "integration-post-series-hidden-" + suffix;
        String lastSlug = "integration-post-series-last-" + suffix;
        long firstId = createPost(session, firstSlug, "第一章", "摘要", "正文", "PUBLISHED", null);
        long hiddenId = createPost(session, hiddenSlug, "草稿章", "摘要", "正文", "DRAFT", null);
        long lastId = createPost(session, lastSlug, "第二章", "摘要", "正文", "PUBLISHED", null);
        long seriesId = createSeries(session, "integration-series-navigation-" + suffix, "导航专栏");
        addSeriesChapter(session, seriesId, firstId);
        addSeriesChapter(session, seriesId, hiddenId);
        addSeriesChapter(session, seriesId, lastId);
        mockMvc.perform(post("/api/admin/series/" + seriesId + "/publish").session(session).with(csrf()))
            .andExpect(status().isOk());

        mockMvc.perform(get("/api/posts/" + firstSlug))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.seriesContext.currentChapterNumber").value(1))
            .andExpect(jsonPath("$.seriesContext.previousChapter").value(org.hamcrest.Matchers.nullValue()))
            .andExpect(jsonPath("$.seriesContext.nextChapter.slug").value(lastSlug))
            .andExpect(jsonPath("$.seriesContext.nextChapter.number").value(2));
        mockMvc.perform(get("/api/posts/" + lastSlug))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.seriesContext.previousChapter.slug").value(firstSlug))
            .andExpect(jsonPath("$.seriesContext.nextChapter").value(org.hamcrest.Matchers.nullValue()));

        long otherSeriesId = createSeries(session, "integration-series-conflict-" + suffix, "冲突专栏");
        mockMvc.perform(post("/api/admin/series/" + otherSeriesId + "/chapters")
                .session(session)
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"postId": %d}
                    """.formatted(firstId)))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("已属于专栏")));
    }

    @Test
    void seriesCannotPublishWithoutPublishedChapter() throws Exception {
        MockHttpSession session = loginAdmin();
        String suffix = String.valueOf(System.currentTimeMillis());
        long draftId = createPost(
            session,
            "integration-post-series-only-draft-" + suffix,
            "仅草稿章节",
            "摘要",
            "正文",
            "DRAFT",
            null
        );
        long seriesId = createSeries(session, "integration-series-only-draft-" + suffix, "仅草稿专栏");
        addSeriesChapter(session, seriesId, draftId);

        mockMvc.perform(post("/api/admin/series/" + seriesId + "/publish")
                .session(session)
                .with(csrf()))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.message").value("专栏至少需要一篇已发布文章才能发布"));

        mockMvc.perform(put("/api/admin/series/" + seriesId + "/chapters/order")
                .session(session)
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"postIds": [%d, %d]}
                    """.formatted(draftId, draftId)))
            .andExpect(status().isBadRequest());
    }

    @Test
    void publicSearchFindsPublishedPostsByContentCategoryAndTitleRank() throws Exception {
        MockHttpSession session = loginAdmin();
        String suffix = String.valueOf(System.currentTimeMillis());
        long categoryId = createCategory(session, "Needle Category " + suffix, "integration-category-" + suffix);
        String titleSlug = "integration-post-search-title-" + suffix;
        String categorySlug = "integration-post-search-category-" + suffix;
        String bodySlug = "integration-post-search-body-" + suffix;
        String draftSlug = "integration-post-search-draft-" + suffix;

        createPost(session, titleSlug, "Needle title match", "General summary", "Body without the search term", "PUBLISHED", null);
        createPost(session, categorySlug, "Category result", "General summary", "Body without the search term", "PUBLISHED", categoryId);
        createPost(session, bodySlug, "Body result", "General summary", "Markdown body contains needle once", "PUBLISHED", null);
        createPost(session, draftSlug, "Needle draft", "This draft must stay private", "Needle should not leak from draft content", "DRAFT", null);

        mockMvc.perform(get("/api/search").param("q", "  nEeDlE  "))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].slug").value(titleSlug))
            .andExpect(jsonPath("$[1].slug").value(categorySlug))
            .andExpect(jsonPath("$[1].category.id").value(categoryId))
            .andExpect(jsonPath("$[1].tags").doesNotExist())
            .andExpect(jsonPath("$[2].slug").value(bodySlug))
            .andExpect(jsonPath("$[*].slug").value(org.hamcrest.Matchers.not(org.hamcrest.Matchers.hasItem(draftSlug))));
    }

    @Test
    void publicSearchReturnsEmptyListForBlankKeyword() throws Exception {
        mockMvc.perform(get("/api/search").param("q", "   "))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$").value(org.hamcrest.Matchers.hasSize(0)));
    }

    @Test
    void deletingCategoryReferencedByDraftReturnsConflict() throws Exception {
        MockHttpSession session = loginAdmin();
        String suffix = String.valueOf(System.currentTimeMillis());
        long categoryId = createCategory(
            session,
            "Referenced Category " + suffix,
            "integration-category-referenced-" + suffix
        );
        createPost(
            session,
            "integration-post-category-draft-" + suffix,
            "Draft referencing category",
            "Summary",
            "Body",
            "DRAFT",
            categoryId
        );

        mockMvc.perform(delete("/api/admin/categories/" + categoryId)
                .session(session)
                .with(csrf()))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.code").value("CONFLICT"))
            .andExpect(jsonPath("$.message").value("该分类仍被文章引用，不能删除"));
    }

    @Test
    void uploadImageRequiresAuthentication() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
            "file",
            "integration-cover.jpg",
            "image/jpeg",
            JPEG_IMAGE
        );

        mockMvc.perform(multipart("/api/admin/uploads/images").file(file).with(csrf()))
            .andExpect(status().isForbidden());
    }

    @Test
    void adminCanUploadImage() throws Exception {
        MockHttpSession session = loginAdmin();
        MockMultipartFile file = new MockMultipartFile(
            "file",
            "integration-cover.jpg",
            "image/jpeg",
            JPEG_IMAGE
        );

        MvcResult uploaded = mockMvc.perform(multipart("/api/admin/uploads/images")
                .file(file)
                .session(session)
                .with(csrf()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.url").value(org.hamcrest.Matchers.startsWith("/uploads/")))
            .andExpect(jsonPath("$.originalFilename").value("integration-cover.jpg"))
            .andExpect(jsonPath("$.contentType").value("image/jpeg"))
            .andExpect(jsonPath("$.size").value(JPEG_IMAGE.length))
            .andReturn();

        String publicUrl = com.jayway.jsonpath.JsonPath
            .read(uploaded.getResponse().getContentAsString(), "$.url");

        mockMvc.perform(get(publicUrl))
            .andExpect(status().isOk())
            .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.header()
                .string("X-Content-Type-Options", "nosniff"))
            .andExpect(content().contentType("image/jpeg"))
            .andExpect(content().bytes(JPEG_IMAGE));
    }

    @Test
    void uploadImageRejectsUnsupportedType() throws Exception {
        MockHttpSession session = loginAdmin();
        MockMultipartFile file = new MockMultipartFile(
            "file",
            "integration-note.txt",
            "text/plain",
            "not an image".getBytes()
        );

        mockMvc.perform(multipart("/api/admin/uploads/images")
                .file(file)
                .session(session)
                .with(csrf()))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.message").value("仅支持 jpg、jpeg、png、gif、webp 图片"));
    }

    @Test
    void uploadImageRejectsLargeFile() throws Exception {
        MockHttpSession session = loginAdmin();
        byte[] content = new byte[5 * 1024 * 1024 + 1];
        Arrays.fill(content, (byte) 1);
        MockMultipartFile file = new MockMultipartFile(
            "file",
            "integration-large.jpg",
            "image/jpeg",
            content
        );

        mockMvc.perform(multipart("/api/admin/uploads/images")
                .file(file)
                .session(session)
                .with(csrf()))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.message").value("图片不能超过 5MB"));
    }

    @Test
    void presenceStatusStartsOfflineAndTracksViewerHeartbeat() throws Exception {
        mockMvc.perform(get("/api/presence"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.online").value(false))
            .andExpect(jsonPath("$.viewerCount").value(0));

        mockMvc.perform(post("/api/presence/viewers")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "visitorId": "integration-viewer"
                    }
                    """))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.viewerCount").value(1));

        jdbcTemplate.update(
            "update presence_viewer_heartbeats set last_seen_at = ? where visitor_id = ?",
            Timestamp.valueOf(LocalDateTime.now().minusMinutes(6)),
            "integration-viewer"
        );

        mockMvc.perform(get("/api/presence"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.viewerCount").value(0));
    }

    @Test
    void presenceUpdateRequiresCollectorToken() throws Exception {
        mockMvc.perform(post("/api/presence")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "activities": []
                    }
                    """))
            .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/presence")
                .header(PRESENCE_REPORT_TOKEN_HEADER, "wrong-token")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "activities": []
                    }
                    """))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void presenceUpdatePublishesWhitelistedActivitiesOnly() throws Exception {
        mockMvc.perform(post("/api/presence")
                .header(PRESENCE_REPORT_TOKEN_HEADER, PRESENCE_REPORT_TOKEN)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "activities": [
                        {
                          "type": "idea",
                          "detail": "secret-project-path"
                        },
                        {
                          "type": "chrome",
                          "detail": "https://example.com/private"
                        },
                        {
                          "type": "unknown-app",
                          "detail": "should not leak"
                        },
                        {
                          "type": "qq_music",
                          "detail": "晴天 - 周杰伦"
                        }
                      ]
                    }
                    """))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.online").value(true))
            .andExpect(jsonPath("$.activities[0].type").value("IDEA"))
            .andExpect(jsonPath("$.activities[0].label").value("作者正在使用 IDEA"))
            .andExpect(jsonPath("$.activities[0].detail").value(org.hamcrest.Matchers.nullValue()))
            .andExpect(jsonPath("$.activities.length()").value(1));

        mockMvc.perform(post("/api/presence")
                .header(PRESENCE_REPORT_TOKEN_HEADER, PRESENCE_REPORT_TOKEN)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "activities": [
                        {
                          "type": "qq_music",
                          "detail": "晴天 - 周杰伦"
                        }
                      ]
                    }
                    """))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.activities[0].type").value("QQ_MUSIC"))
            .andExpect(jsonPath("$.activities[0].label").value("作者正在听：晴天 - 周杰伦"))
            .andExpect(jsonPath("$.activities.length()").value(1));

        mockMvc.perform(post("/api/presence")
                .header(PRESENCE_REPORT_TOKEN_HEADER, PRESENCE_REPORT_TOKEN)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "activities": [
                        {
                          "type": "codex"
                        }
                      ]
                    }
                    """))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.activities[0].type").value("CODEX"))
            .andExpect(jsonPath("$.activities[0].label").value("作者正在使用 Codex"))
            .andExpect(jsonPath("$.activities.length()").value(1));
    }

    @Test
    void musicOptInAndJournalPrivacy() throws Exception {
        String payload = """
            {"activities":[{"type":"IDEA","detail":"never-send-file-name"},{"type":"music","detail":"Test - Artist",
              "artwork":"/9j/AA=="}],"shareMusic":true}
            """;
        mockMvc.perform(post("/api/presence").header(PRESENCE_REPORT_TOKEN_HEADER, PRESENCE_REPORT_TOKEN)
                .contentType(MediaType.APPLICATION_JSON).content(payload))
            .andExpect(status().isOk()).andExpect(jsonPath("$.activities.length()").value(2))
            .andExpect(jsonPath("$.activities[1].artwork").value("/9j/AA=="));
        jdbcTemplate.update("update presence_status_snapshot set share_music = false");
        mockMvc.perform(get("/api/presence")).andExpect(jsonPath("$.activities.length()").value(1));
        jdbcTemplate.update("update presence_status_snapshot set share_music = true");
        mockMvc.perform(get("/api/presence")).andExpect(jsonPath("$.activities.length()").value(2));
        mockMvc.perform(post("/api/presence").header(PRESENCE_REPORT_TOKEN_HEADER, PRESENCE_REPORT_TOKEN)
                .contentType(MediaType.APPLICATION_JSON).content(payload.replace("true", "false")))
            .andExpect(status().isOk()).andExpect(jsonPath("$.activities.length()").value(1));
        mockMvc.perform(get("/api/presence/day")).andExpect(status().isOk())
            .andExpect(jsonPath("$.spans[0].category").value("code"))
            .andExpect(jsonPath("$.spans[0].detail").doesNotExist());
        mockMvc.perform(get("/api/presence/day?daysAgo=7")).andExpect(status().isBadRequest());
    }

    @Test
    void wavesRequireAcknowledgmentAndLimitVisitors() throws Exception {
        String wave = """
            {"visitorId":"card-visitor"}
            """;
        mockMvc.perform(post("/api/presence/wave").contentType(MediaType.APPLICATION_JSON).content(wave))
            .andExpect(status().isNoContent());
        mockMvc.perform(post("/api/presence/wave").contentType(MediaType.APPLICATION_JSON).content(wave))
            .andExpect(status().isTooManyRequests());
        mockMvc.perform(post("/api/presence/waves").contentType(MediaType.APPLICATION_JSON).content("{}"))
            .andExpect(status().isUnauthorized());
        String ack = mockMvc.perform(post("/api/presence/waves").header(PRESENCE_REPORT_TOKEN_HEADER, PRESENCE_REPORT_TOKEN)
                .contentType(MediaType.APPLICATION_JSON).content("{}"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.count").value(1))
            .andReturn().getResponse().getContentAsString();
        mockMvc.perform(post("/api/presence/waves").header(PRESENCE_REPORT_TOKEN_HEADER, PRESENCE_REPORT_TOKEN)
                .contentType(MediaType.APPLICATION_JSON).content(ack))
            .andExpect(status().isOk()).andExpect(jsonPath("$.count").value(0));
    }

    @Test
    void presenceDurationFollowsContinuousHeartbeatsOnly() throws Exception {
        reportActivity("IDEA", 0);
        jdbcTemplate.update("update presence_activities set started_at = ?", LocalDateTime.now().minusMinutes(42));
        reportActivity("IDEA", 42);
        reportActivity("CHROME", 0);
        jdbcTemplate.update("update presence_activities set started_at = ?", LocalDateTime.now().minusMinutes(42));
        jdbcTemplate.update("update presence_status_snapshot set last_seen_at = ?", LocalDateTime.now().minusMinutes(5));
        reportActivity("CHROME", 0);
    }

    private void reportActivity(String type, int minutes) throws Exception {
        mockMvc.perform(post("/api/presence")
                .header(PRESENCE_REPORT_TOKEN_HEADER, PRESENCE_REPORT_TOKEN)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"activities":[{"type":"%s"}]}
                    """.formatted(type)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.activities[0].durationMinutes").value(minutes));
    }

    @Test
    void presenceBecomesOfflineAfterHeartbeatTimeout() throws Exception {
        mockMvc.perform(post("/api/presence")
                .header(PRESENCE_REPORT_TOKEN_HEADER, PRESENCE_REPORT_TOKEN)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "activities": [
                        {
                          "type": "terminal"
                        }
                      ]
                    }
                    """))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.online").value(true));

        jdbcTemplate.update(
            "update presence_status_snapshot set last_seen_at = ? where id = 1",
            Timestamp.valueOf(LocalDateTime.now().minusMinutes(4))
        );

        mockMvc.perform(get("/api/presence"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.online").value(false))
            .andExpect(jsonPath("$.activities[0].type").value("TERMINAL"))
            .andExpect(jsonPath("$.activities.length()").value(1));

        jdbcTemplate.update(
            "update presence_status_snapshot set last_seen_at = ? where id = 1",
            Timestamp.valueOf(LocalDateTime.now().minusHours(25))
        );

        mockMvc.perform(get("/api/presence"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.online").value(false))
            .andExpect(jsonPath("$.activities.length()").value(0));
    }

    @Test
    void postCommentToggleDefaultsOffAndCanBeEnabled() throws Exception {
        MockHttpSession session = loginAdmin();
        String slug = "integration-post-comment-toggle-" + System.currentTimeMillis();
        long postId = createPost(session, slug, "Toggle comments", "Summary", "Body", "PUBLISHED", null);

        mockMvc.perform(get("/api/posts"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[?(@.id == " + postId + ")].wordCount").value(org.hamcrest.Matchers.contains(1)));

        mockMvc.perform(get("/api/posts/" + slug))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.commentsEnabled").value(false));
        mockMvc.perform(get("/api/posts/" + slug + "/comments"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$").value(org.hamcrest.Matchers.hasSize(0)));
        mockMvc.perform(post("/api/posts/" + slug + "/comments")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "authorName": "Reader",
                      "authorEmail": "reader@example.com",
                      "content": "This comment must stay disabled."
                    }
                    """))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.message").value("该文章未开启评论"));

        mockMvc.perform(put("/api/admin/posts/" + postId)
                .session(session)
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "title": "Toggle comments",
                      "slug": "%s",
                      "summary": "Summary",
                      "contentMarkdown": "Body",
                      "status": "PUBLISHED",
                      "commentsEnabled": true,
                      "categoryId": null
                    }
                    """.formatted(slug)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.commentsEnabled").value(true));

        mockMvc.perform(get("/api/posts/" + slug))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.commentsEnabled").value(true));
    }

    @Test
    void publicCommentsSupportApprovalAndTwoLevelReplies() throws Exception {
        commentProperties.getModeration().setMockVerdict("APPROVED");
        MockHttpSession session = loginAdmin();
        String slug = "integration-post-comments-" + System.currentTimeMillis();
        createPost(session, slug, "Commented post", "Summary", "Body", "PUBLISHED", null, true);

        MvcResult comment = mockMvc.perform(post("/api/posts/" + slug + "/comments")
                .header("X-Forwarded-For", "192.168.12.23")
                .header("User-Agent", "Integration Browser")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "authorName": "Reader",
                      "authorEmail": "reader@example.com",
                      "content": "This is a useful comment."
                    }
                    """))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("APPROVED"))
            .andExpect(jsonPath("$.comment.ipDisplay").value("192.168.*.*"))
            .andReturn();

        Integer commentId = com.jayway.jsonpath.JsonPath.read(comment.getResponse().getContentAsString(), "$.comment.id");

        mockMvc.perform(post("/api/posts/" + slug + "/comments")
                .header("X-Forwarded-For", "192.168.12.24")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "parentId": %d,
                      "authorName": "Reply Reader",
                      "authorEmail": "reply@example.com",
                      "content": "Thanks for the post."
                    }
                    """.formatted(commentId)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("APPROVED"));

        mockMvc.perform(get("/api/posts/" + slug + "/comments"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].authorName").value("Reader"))
            .andExpect(jsonPath("$[0].authorEmail").doesNotExist())
            .andExpect(jsonPath("$[0].replies[0].authorName").value("Reply Reader"))
            .andExpect(jsonPath("$[0].replies[0].ipDisplay").value("192.168.*.*"));
    }

    @Test
    void commentModerationRejectsOrQueuesBeforePublicDisplay() throws Exception {
        MockHttpSession session = loginAdmin();
        String slug = "integration-post-moderation-" + System.currentTimeMillis();
        createPost(session, slug, "Moderated post", "Summary", "Body", "PUBLISHED", null, true);

        commentProperties.getModeration().setMockVerdict("REJECTED");
        mockMvc.perform(post("/api/posts/" + slug + "/comments")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "authorName": "Spammer",
                      "authorEmail": "spam@example.com",
                      "content": "Bad comment"
                    }
                    """))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("REJECTED"));

        commentProperties.getModeration().setMockVerdict("REVIEW");
        mockMvc.perform(post("/api/posts/" + slug + "/comments")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "authorName": "Needs Review",
                      "authorEmail": "review@example.com",
                      "content": "Please review this comment"
                    }
                    """))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("PENDING"));

        mockMvc.perform(get("/api/posts/" + slug + "/comments"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$").value(org.hamcrest.Matchers.hasSize(0)));

        MvcResult pendingList = mockMvc.perform(get("/api/admin/comments")
                .session(session)
                .param("status", "PENDING"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].authorEmail").value("review@example.com"))
            .andReturn();
        Integer pendingId = com.jayway.jsonpath.JsonPath.read(pendingList.getResponse().getContentAsString(), "$[0].id");
        mockMvc.perform(post("/api/admin/comments/" + pendingId + "/approve")
                .session(session)
                .with(csrf()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("APPROVED"))
            .andExpect(jsonPath("$.manualOverride").value(true));

        mockMvc.perform(get("/api/posts/" + slug + "/comments"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].authorName").value("Needs Review"));
    }

    @Test
    void adminCommentsRequireAuthenticationAndSupportFiltering() throws Exception {
        commentProperties.getModeration().setMockVerdict("REVIEW");
        MockHttpSession session = loginAdmin();
        String slug = "integration-post-admin-comments-" + System.currentTimeMillis();
        createPost(session, slug, "Admin comments post", "Summary", "Body", "PUBLISHED", null, true);

        mockMvc.perform(post("/api/posts/" + slug + "/comments")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "authorName": "Pending Reader",
                      "authorEmail": "pending@example.com",
                      "content": "Pending comment"
                    }
                    """))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("PENDING"));

        mockMvc.perform(get("/api/admin/comments"))
            .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/admin/comments").session(session).param("status", "PENDING"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].authorEmail").value("pending@example.com"))
            .andExpect(jsonPath("$[0].moderationVerdict").value("REVIEW"));
    }

    @Test
    void commentSubmissionValidatesFieldsAndRateLimitsByIp() throws Exception {
        commentProperties.getModeration().setMockVerdict("APPROVED");
        commentProperties.setMaxSubmissionsPerWindow(2);
        MockHttpSession session = loginAdmin();
        String slug = "integration-post-comment-limits-" + System.currentTimeMillis();
        createPost(session, slug, "Comment limit post", "Summary", "Body", "PUBLISHED", null, true);

        mockMvc.perform(post("/api/posts/" + slug + "/comments")
                .header("X-Forwarded-For", "203.0.113.10")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "authorName": "Reader",
                      "authorEmail": "not-an-email",
                      "content": "x"
                    }
                    """))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));

        mockMvc.perform(post("/api/posts/" + slug + "/comments")
                .header("X-Forwarded-For", "203.0.113.10")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "authorName": "Reader One",
                      "authorEmail": "reader-one@example.com",
                      "content": "First valid comment."
                    }
                    """))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("APPROVED"));

        mockMvc.perform(post("/api/posts/" + slug + "/comments")
                .header("X-Forwarded-For", "203.0.113.10")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "authorName": "Reader Two",
                      "authorEmail": "reader-two@example.com",
                      "content": "Second valid comment."
                    }
                    """))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("APPROVED"));

        mockMvc.perform(post("/api/posts/" + slug + "/comments")
                .header("X-Forwarded-For", "203.0.113.10")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "authorName": "Reader Three",
                      "authorEmail": "reader-three@example.com",
                      "content": "Third comment should be rate limited."
                    }
                    """))
            .andExpect(status().isTooManyRequests())
            .andExpect(jsonPath("$.code").value("RATE_LIMITED"));
    }

    @Test
    void rssSitemapAndRobotsExposePublishedPublicUrlsOnly() throws Exception {
        siteProperties.setSiteUrl("https://blog.example.test");
        MockHttpSession session = loginAdmin();
        String publishedSlug = "integration-post-seo-" + System.currentTimeMillis();
        String draftSlug = "integration-post-seo-draft-" + System.currentTimeMillis();
        long categoryId = createCategory(
            session,
            "RSS Category " + publishedSlug,
            "integration-category-rss-" + System.currentTimeMillis()
        );
        createPost(session, publishedSlug, "RSS visible post", "RSS summary", "Published body", "PUBLISHED", categoryId);
        createPost(session, draftSlug, "RSS hidden draft", "Draft summary", "Draft body", "DRAFT", null);

        mockMvc.perform(get("/rss.xml"))
            .andExpect(status().isOk())
            .andExpect(content().string(org.hamcrest.Matchers.containsString("<rss version=\"2.0\">")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("RSS visible post")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("<category>RSS Category " + publishedSlug + "</category>")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("https://blog.example.test/posts/" + publishedSlug)))
            .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("RSS hidden draft"))))
            .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("Published body"))));

        mockMvc.perform(get("/sitemap.xml"))
            .andExpect(status().isOk())
            .andExpect(content().string(org.hamcrest.Matchers.containsString("https://blog.example.test/")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("https://blog.example.test/series")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("https://blog.example.test/notes</loc>")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("https://blog.example.test/explore")))
            .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("https://blog.example.test/projects"))))
            .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("https://blog.example.test/archive"))))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("https://blog.example.test/posts/" + publishedSlug)))
            .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString(draftSlug))))
            .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("/admin"))));

        mockMvc.perform(get("/robots.txt"))
            .andExpect(status().isOk())
            .andExpect(content().string(org.hamcrest.Matchers.containsString("Disallow: /admin")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("Disallow: /api/admin")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("Disallow: /notes/write")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("Sitemap: https://blog.example.test/sitemap.xml")));
    }

    @Test
    void dashboardRequiresAuthentication() throws Exception {
        mockMvc.perform(get("/api/admin/dashboard"))
            .andExpect(status().isForbidden());
    }

    @Test
    void publicPostReadsAreDedupedAndExposedInDashboard() throws Exception {
        MockHttpSession session = loginAdmin();
        String slug = "integration-post-dashboard-" + System.currentTimeMillis();
        String draftSlug = "integration-post-dashboard-draft-" + System.currentTimeMillis();
        createPost(session, slug, "Dashboard readable post", "Summary", "Body", "PUBLISHED", null);
        createPost(session, draftSlug, "Dashboard draft post", "Summary", "Draft body", "DRAFT", null);

        mockMvc.perform(get("/api/posts/" + slug)
                .header("X-Forwarded-For", "10.10.10.10")
                .header("User-Agent", "Dashboard Test Browser"))
            .andExpect(status().isOk());
        mockMvc.perform(get("/api/posts/" + slug)
                .header("X-Forwarded-For", "10.10.10.10")
                .header("User-Agent", "Dashboard Test Browser"))
            .andExpect(status().isOk());
        mockMvc.perform(get("/api/posts/" + slug)
                .header("X-Forwarded-For", "10.10.10.11")
                .header("User-Agent", "Dashboard Test Browser"))
            .andExpect(status().isOk());
        mockMvc.perform(get("/api/posts/" + draftSlug)
                .header("X-Forwarded-For", "10.10.10.12")
                .header("User-Agent", "Dashboard Test Browser"))
            .andExpect(status().isNotFound());

        Integer rawEvents = jdbcTemplate.queryForObject("select count(*) from post_read_events", Integer.class);
        Integer countedEvents = jdbcTemplate.queryForObject(
            "select count(*) from post_read_events where counted = true",
            Integer.class
        );
        org.assertj.core.api.Assertions.assertThat(rawEvents).isEqualTo(2);
        org.assertj.core.api.Assertions.assertThat(countedEvents).isEqualTo(2);
        Long durableReadCount = jdbcTemplate.queryForObject(
            "select read_count from posts where slug = ?",
            Long.class,
            slug
        );
        org.assertj.core.api.Assertions.assertThat(durableReadCount).isEqualTo(2L);

        mockMvc.perform(get("/api/admin/dashboard").session(session))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totalReads").value(2))
            .andExpect(jsonPath("$.todayReads").value(2))
            .andExpect(jsonPath("$.readTrend.length()").value(7))
            .andExpect(jsonPath("$.readTrend[6].reads").value(2))
            .andExpect(jsonPath("$.hotPosts[0].slug").value(slug))
            .andExpect(jsonPath("$.hotPosts[0].readCount").value(2))
            .andExpect(jsonPath("$.activities[*].actionType").value(org.hamcrest.Matchers.hasItem("CREATE_POST")));

        jdbcTemplate.update(
            "update post_read_events set created_at = ? where post_id = (select id from posts where slug = ?)",
            Timestamp.valueOf(LocalDateTime.now().minusDays(91)),
            slug
        );
        readEventService.cleanupExpiredReadEvents();

        Integer retainedEvents = jdbcTemplate.queryForObject("select count(*) from post_read_events", Integer.class);
        Long retainedReadCount = jdbcTemplate.queryForObject(
            "select read_count from posts where slug = ?",
            Long.class,
            slug
        );
        org.assertj.core.api.Assertions.assertThat(retainedEvents).isZero();
        org.assertj.core.api.Assertions.assertThat(retainedReadCount).isEqualTo(2L);

        mockMvc.perform(get("/api/admin/dashboard").session(session))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totalReads").value(2))
            .andExpect(jsonPath("$.hotPosts[0].readCount").value(2));
    }

    private MockHttpSession loginAdmin() throws Exception {
        MvcResult login = mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "username": "admin",
                      "password": "admin123"
                    }
                    """))
            .andExpect(status().isOk())
            .andReturn();
        return (MockHttpSession) login.getRequest().getSession(false);
    }

    private long createCategory(MockHttpSession session, String name, String slug) throws Exception {
        MvcResult created = mockMvc.perform(post("/api/admin/categories")
                .session(session)
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "name": "%s",
                      "slug": "%s"
                    }
                    """.formatted(name, slug)))
            .andExpect(status().isOk())
            .andReturn();
        Integer id = com.jayway.jsonpath.JsonPath.read(created.getResponse().getContentAsString(), "$.id");
        return id.longValue();
    }

    private long createPost(
        MockHttpSession session,
        String slug,
        String title,
        String summary,
        String contentMarkdown,
        String status,
        Long categoryId
    ) throws Exception {
        return createPost(session, slug, title, summary, contentMarkdown, status, categoryId, false);
    }

    private long createPost(
        MockHttpSession session,
        String slug,
        String title,
        String summary,
        String contentMarkdown,
        String status,
        Long categoryId,
        boolean commentsEnabled
    ) throws Exception {
        String categoryJson = categoryId == null ? "null" : categoryId.toString();
        MvcResult created = mockMvc.perform(post("/api/admin/posts")
                .session(session)
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "title": "%s",
                      "slug": "%s",
                      "summary": "%s",
                      "contentMarkdown": "%s",
                      "status": "%s",
                      "commentsEnabled": %s,
                      "categoryId": %s
                    }
                    """.formatted(title, slug, summary, contentMarkdown, status, commentsEnabled, categoryJson)))
            .andExpect(status().isOk())
            .andReturn();
        Integer id = com.jayway.jsonpath.JsonPath.read(created.getResponse().getContentAsString(), "$.id");
        return id.longValue();
    }

    private long createSeries(MockHttpSession session, String slug, String title) throws Exception {
        MvcResult created = mockMvc.perform(post("/api/admin/series")
                .session(session)
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "title": "%s",
                      "slug": "%s",
                      "description": "集成测试专栏",
                      "status": "DRAFT",
                      "progressStatus": "ONGOING"
                    }
                    """.formatted(title, slug)))
            .andExpect(status().isOk())
            .andReturn();
        Integer id = com.jayway.jsonpath.JsonPath.read(created.getResponse().getContentAsString(), "$.id");
        return id.longValue();
    }

    private void addSeriesChapter(MockHttpSession session, long seriesId, long postId) throws Exception {
        mockMvc.perform(post("/api/admin/series/" + seriesId + "/chapters")
                .session(session)
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"postId": %d}
                    """.formatted(postId)))
            .andExpect(status().isOk());
    }
}
