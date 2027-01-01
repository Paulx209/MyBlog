package cn.timothy.blog;

import static org.assertj.core.api.Assertions.assertThat;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

class InitialSchemaBaselineTests {

    @Test
    void emptyDatabaseUsesVersion14SnapshotAndCanRestartWithoutReplayingHistory() {
        var source = new DriverManagerDataSource("jdbc:h2:mem:initial_schema_" + System.nanoTime()
            + ";MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1", "sa", "");
        Flyway flyway = Flyway.configure().dataSource(source)
            .locations("classpath:db/migration", "classpath:db/baseline").load();
        assertThat(flyway.migrate().migrationsExecuted).isEqualTo(5);
        assertThat(flyway.info().applied()[0].getType().toString()).isEqualTo("SQL_BASELINE");
        assertThat(flyway.info().current().getVersion().getVersion()).isEqualTo("19");
        var jdbc = new JdbcTemplate(source);
        assertThat(jdbc.queryForObject("select count(*) from analytics_pages", Integer.class)).isZero();
        assertThat(jdbc.queryForObject("select count(*) from short_notes", Integer.class)).isZero();
        assertThat(jdbc.queryForObject("select count(*) from posts where slug = 'eventually-consistent-revisited'",
            Integer.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject("select count(*) from information_schema.tables where lower(table_name) "
            + "in ('tags', 'post_tags', 'b14_seed_eventual_consistency')", Integer.class)).isZero();
        assertThat(flyway.migrate().migrationsExecuted).isZero();
        assertThat(jdbc.queryForObject("select count(*) from posts", Integer.class)).isEqualTo(1);
    }
}
