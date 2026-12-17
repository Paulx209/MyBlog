package cn.timothy.blog;

import static org.assertj.core.api.Assertions.assertThat;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

class TagRetirementMigrationTests {

    @Test
    void v12DropsTagTablesAndPreservesPostsAndCategories() {
        String databaseName = "tag_retirement_" + System.nanoTime();
        String jdbcUrl = "jdbc:h2:mem:" + databaseName
            + ";MODE=MySQL;DATABASE_TO_LOWER=TRUE;CASE_INSENSITIVE_IDENTIFIERS=TRUE;DB_CLOSE_DELAY=-1";
        DriverManagerDataSource dataSource = new DriverManagerDataSource(jdbcUrl, "sa", "");

        Flyway.configure()
            .dataSource(dataSource)
            .locations("classpath:db/migration")
            .target("1")
            .load()
            .migrate();

        JdbcTemplate jdbcTemplate = new JdbcTemplate(dataSource);
        jdbcTemplate.update("insert into categories (name, slug) values (?, ?)", "Java", "java");
        jdbcTemplate.update("insert into tags (name, slug) values (?, ?)", "Spring", "spring");
        Long categoryId = jdbcTemplate.queryForObject(
            "select id from categories where slug = ?",
            Long.class,
            "java"
        );
        Long tagId = jdbcTemplate.queryForObject("select id from tags where slug = ?", Long.class, "spring");
        jdbcTemplate.update(
            """
            insert into posts (category_id, title, slug, content_markdown, status)
            values (?, ?, ?, ?, ?)
            """,
            categoryId,
            "Migration survivor",
            "migration-survivor",
            "Body",
            "PUBLISHED"
        );
        Long postId = jdbcTemplate.queryForObject(
            "select id from posts where slug = ?",
            Long.class,
            "migration-survivor"
        );
        jdbcTemplate.update("insert into post_tags (post_id, tag_id) values (?, ?)", postId, tagId);

        Flyway.configure()
            .dataSource(dataSource)
            .locations("classpath:db/migration")
            .load()
            .migrate();

        Integer retiredTableCount = jdbcTemplate.queryForObject(
            """
            select count(*)
            from information_schema.tables
            where lower(table_name) in ('post_tags', 'tags')
            """,
            Integer.class
        );
        assertThat(retiredTableCount).isZero();
        assertThat(jdbcTemplate.queryForObject(
            "select count(*) from categories where id = ?",
            Integer.class,
            categoryId
        )).isOne();
        assertThat(jdbcTemplate.queryForObject(
            "select count(*) from posts where id = ? and category_id = ?",
            Integer.class,
            postId,
            categoryId
        )).isOne();
    }
}
