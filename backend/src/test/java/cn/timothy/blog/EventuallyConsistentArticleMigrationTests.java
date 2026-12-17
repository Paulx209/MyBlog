package cn.timothy.blog;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.time.LocalDateTime;
import javax.sql.DataSource;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.MigrationVersion;
import org.flywaydb.core.api.configuration.FluentConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

class EventuallyConsistentArticleMigrationTests {

    private static final String ARTICLE_SLUG = "eventually-consistent-revisited";
    private static final String ARTICLE_TITLE = "Eventually Consistent - Revisited";
    private static final String CATEGORY_NAME = "分布式系统";
    private static final String CATEGORY_SLUG = "distributed-systems";

    @Test
    void localProfileRunsFlywayBeforeJpaValidation() throws IOException {
        var propertySource = new YamlPropertySourceLoader()
            .load("application-local", new ClassPathResource("application-local.yml"))
            .get(0);

        assertThat(propertySource.getProperty("spring.flyway.enabled")).isEqualTo(true);
        assertThat(propertySource.getProperty("spring.flyway.baseline-on-migrate")).isEqualTo(true);
        assertThat(String.valueOf(propertySource.getProperty("spring.flyway.baseline-version")))
            .isEqualTo("12");
        assertThat(propertySource.getProperty("spring.jpa.hibernate.ddl-auto")).isEqualTo("validate");
    }

    @Test
    void legacyLocalDatabaseWithoutFlywayHistoryIsBaselinedAndMigrated() {
        TestDatabase database = databaseAtVersion("11");
        JdbcTemplate jdbc = database.jdbc();
        jdbc.execute("drop table flyway_schema_history");

        Flyway.configure()
            .dataSource(database.dataSource())
            .locations("classpath:db/migration")
            .baselineOnMigrate(true)
            .baselineVersion(MigrationVersion.fromVersion("12"))
            .load()
            .migrate();

        assertThat(jdbc.queryForObject(
            "select count(*) from posts where slug = ?",
            Integer.class,
            ARTICLE_SLUG
        )).isOne();
        assertThat(jdbc.queryForObject(
            """
            select count(*)
            from information_schema.tables
            where lower(table_name) in ('post_tags', 'tags')
            """,
            Integer.class
        )).isZero();
    }

    @Test
    void cleanDatabasePublishesFormattedArticle() {
        TestDatabase database = databaseAtVersion(null);
        JdbcTemplate jdbc = database.jdbc();

        assertThat(jdbc.queryForObject(
            "select count(*) from posts where slug = ?",
            Integer.class,
            ARTICLE_SLUG
        )).isOne();
        assertThat(jdbc.queryForObject(
            "select title from posts where slug = ?",
            String.class,
            ARTICLE_SLUG
        )).isEqualTo(ARTICLE_TITLE);
        assertThat(jdbc.queryForObject(
            "select status from posts where slug = ?",
            String.class,
            ARTICLE_SLUG
        )).isEqualTo("PUBLISHED");
        assertThat(jdbc.queryForObject(
            "select comments_enabled from posts where slug = ?",
            Boolean.class,
            ARTICLE_SLUG
        )).isFalse();
        assertThat(jdbc.queryForObject(
            "select published_at from posts where slug = ?",
            LocalDateTime.class,
            ARTICLE_SLUG
        )).isEqualTo(LocalDateTime.of(2026, 8, 18, 0, 0));
        assertThat(jdbc.queryForObject(
            """
            select c.slug
            from posts p
            join categories c on c.id = p.category_id
            where p.slug = ?
            """,
            String.class,
            ARTICLE_SLUG
        )).isEqualTo(CATEGORY_SLUG);

        String markdown = articleMarkdown(jdbc);
        assertThat(markdown)
            .contains("Werner Vogels")
            .contains("https://www.allthingsdistributed.com/2008/12/eventually_consistent.html")
            .contains("CAP 中的一致性")
            .contains("ACID 中的一致性")
            .contains("W + R > N")
            .contains("集合相交本身并不是普适的强一致性证明")
            .contains("## 工程设计检查清单")
            .contains("| 模型 | 客户端能依赖的保证 | 常见用途 |");

        assertThat(jdbc.queryForObject(
            """
            select count(*)
            from information_schema.tables
            where lower(table_name) in ('post_tags', 'tags')
            """,
            Integer.class
        )).isZero();
    }

    @Test
    void exactCategoryIsReusedWithoutOverwritingMetadata() {
        TestDatabase database = databaseAtVersion("12");
        JdbcTemplate jdbc = database.jdbc();
        jdbc.update(
            "insert into categories (name, slug, icon, description) values (?, ?, ?, ?)",
            CATEGORY_NAME,
            CATEGORY_SLUG,
            "custom-icon",
            "用户维护的描述"
        );
        Long categoryId = categoryIdBySlug(jdbc, CATEGORY_SLUG);

        migrateLatest(database.dataSource());

        assertThat(articleCategoryId(jdbc)).isEqualTo(categoryId);
        assertThat(jdbc.queryForObject(
            "select icon from categories where id = ?",
            String.class,
            categoryId
        )).isEqualTo("custom-icon");
        assertThat(jdbc.queryForObject(
            "select description from categories where id = ?",
            String.class,
            categoryId
        )).isEqualTo("用户维护的描述");
    }

    @Test
    void sameNameCategoryIsFallbackWhenCanonicalSlugIsMissing() {
        TestDatabase database = databaseAtVersion("12");
        JdbcTemplate jdbc = database.jdbc();
        jdbc.update(
            "insert into categories (name, slug, icon) values (?, ?, ?)",
            CATEGORY_NAME,
            "legacy-distributed",
            "legacy"
        );
        Long categoryId = categoryIdBySlug(jdbc, "legacy-distributed");

        migrateLatest(database.dataSource());

        assertThat(articleCategoryId(jdbc)).isEqualTo(categoryId);
        assertThat(jdbc.queryForObject(
            "select count(*) from categories where slug = ?",
            Integer.class,
            CATEGORY_SLUG
        )).isZero();
    }

    @Test
    void canonicalSlugWinsWhenNameAndSlugMatchDifferentRows() {
        TestDatabase database = databaseAtVersion("12");
        JdbcTemplate jdbc = database.jdbc();
        jdbc.update(
            "insert into categories (name, slug, icon) values (?, ?, ?)",
            "架构设计",
            CATEGORY_SLUG,
            "architecture"
        );
        Long canonicalSlugId = categoryIdBySlug(jdbc, CATEGORY_SLUG);
        jdbc.update(
            "insert into categories (name, slug, icon) values (?, ?, ?)",
            CATEGORY_NAME,
            "distributed-systems-legacy",
            "legacy"
        );

        migrateLatest(database.dataSource());

        assertThat(articleCategoryId(jdbc)).isEqualTo(canonicalSlugId);
        assertThat(jdbc.queryForObject(
            "select name from categories where id = ?",
            String.class,
            canonicalSlugId
        )).isEqualTo("架构设计");
    }

    @Test
    void canonicalArticleIsNormalizedWhileIdentityAndCreationTimeArePreserved() {
        TestDatabase database = databaseAtVersion("12");
        JdbcTemplate jdbc = database.jdbc();
        jdbc.update(
            "insert into categories (name, slug) values (?, ?)",
            CATEGORY_NAME,
            CATEGORY_SLUG
        );
        jdbc.update(
            """
            insert into posts (
                title, slug, summary, content_markdown, status,
                comments_enabled, published_at, created_at
            ) values (?, ?, ?, ?, ?, ?, ?, ?)
            """,
            "旧标题",
            ARTICLE_SLUG,
            "旧摘要",
            "旧正文",
            "DRAFT",
            true,
            LocalDateTime.of(2024, 1, 1, 0, 0),
            LocalDateTime.of(2024, 1, 2, 3, 4, 5)
        );
        Long articleId = articleId(jdbc, ARTICLE_SLUG);
        LocalDateTime createdAt = jdbc.queryForObject(
            "select created_at from posts where id = ?",
            LocalDateTime.class,
            articleId
        );

        migrateLatest(database.dataSource());

        assertThat(articleId(jdbc, ARTICLE_SLUG)).isEqualTo(articleId);
        assertThat(jdbc.queryForObject(
            "select created_at from posts where id = ?",
            LocalDateTime.class,
            articleId
        )).isEqualTo(createdAt);
        assertThat(jdbc.queryForObject(
            "select title from posts where id = ?",
            String.class,
            articleId
        )).isEqualTo(ARTICLE_TITLE);
        assertThat(jdbc.queryForObject(
            "select status from posts where id = ?",
            String.class,
            articleId
        )).isEqualTo("PUBLISHED");
        assertThat(articleMarkdown(jdbc)).contains("## Dynamo 带来的真正启发");
    }

    @Test
    void sameTitleWithDifferentSlugIsPreservedAlongsideCanonicalArticle() {
        TestDatabase database = databaseAtVersion("12");
        JdbcTemplate jdbc = database.jdbc();
        jdbc.update(
            """
            insert into posts (title, slug, summary, content_markdown, status, comments_enabled)
            values (?, ?, ?, ?, ?, ?)
            """,
            ARTICLE_TITLE,
            "legacy-eventually-consistent",
            "用户摘要",
            "用户正文",
            "PUBLISHED",
            false
        );

        migrateLatest(database.dataSource());

        assertThat(jdbc.queryForObject(
            "select count(*) from posts where title = ?",
            Integer.class,
            ARTICLE_TITLE
        )).isEqualTo(2);
        assertThat(jdbc.queryForObject(
            "select content_markdown from posts where slug = ?",
            String.class,
            "legacy-eventually-consistent"
        )).isEqualTo("用户正文");
        assertThat(jdbc.queryForObject(
            "select count(*) from posts where slug = ?",
            Integer.class,
            ARTICLE_SLUG
        )).isOne();
    }

    private TestDatabase databaseAtVersion(String targetVersion) {
        String databaseName = "eventual_article_" + System.nanoTime();
        String jdbcUrl = "jdbc:h2:mem:" + databaseName
            + ";MODE=MySQL;DATABASE_TO_LOWER=TRUE;CASE_INSENSITIVE_IDENTIFIERS=TRUE;DB_CLOSE_DELAY=-1";
        DriverManagerDataSource dataSource = new DriverManagerDataSource(jdbcUrl, "sa", "");
        FluentConfiguration configuration = Flyway.configure()
            .dataSource(dataSource)
            .locations("classpath:db/migration");
        if (targetVersion != null) {
            configuration.target(targetVersion);
        }
        configuration.load().migrate();
        return new TestDatabase(dataSource, new JdbcTemplate(dataSource));
    }

    private void migrateLatest(DataSource dataSource) {
        Flyway.configure()
            .dataSource(dataSource)
            .locations("classpath:db/migration")
            .load()
            .migrate();
    }

    private String articleMarkdown(JdbcTemplate jdbc) {
        return jdbc.queryForObject(
            "select content_markdown from posts where slug = ?",
            String.class,
            ARTICLE_SLUG
        );
    }

    private Long articleCategoryId(JdbcTemplate jdbc) {
        return jdbc.queryForObject(
            "select category_id from posts where slug = ?",
            Long.class,
            ARTICLE_SLUG
        );
    }

    private Long articleId(JdbcTemplate jdbc, String slug) {
        return jdbc.queryForObject("select id from posts where slug = ?", Long.class, slug);
    }

    private Long categoryIdBySlug(JdbcTemplate jdbc, String slug) {
        return jdbc.queryForObject("select id from categories where slug = ?", Long.class, slug);
    }

    private record TestDatabase(DataSource dataSource, JdbcTemplate jdbc) {
    }
}
