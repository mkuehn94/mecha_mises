package zone.ancap.mechamises.infrastructure.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import java.util.UUID;
import org.flywaydb.core.Flyway;
import org.jdbi.v3.core.Jdbi;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import zone.ancap.mechamises.domain.answering.DraftId;
import zone.ancap.mechamises.domain.answering.Source;
import zone.ancap.mechamises.infrastructure.answering.adapter.out.JdbiDrafts;

class LegacyUpgradeTest {
    @Test
    void existingWikiCredentialsVersionsAndHistoryStayWithMcp(@TempDir Path temp) {
        var ds = new DriverManagerDataSource("jdbc:sqlite:" + temp.resolve("wiki.db"));
        Flyway.configure().dataSource(ds).target("29").load().migrate();
        var db = Jdbi.create(ds);
        db.useHandle(h -> {
            h.execute(
                    "INSERT INTO wiki_server VALUES ('EN',7,1,'https://wiki.example/mcp',15,30,3,'Sources','cipher','admin',42)");
            h.execute("""
                 INSERT INTO wiki_call(x_account_id,test,language,endpoint,tool,argument,started_at,status)
                 VALUES ('42',0,'EN','https://wiki.example/mcp','wiki_search','tax',42,'OK')
                 """);
        });
        Flyway.configure().dataSource(ds).load().migrate();
        db.useHandle(h -> {
            assertThat(h.createQuery(
                                    "SELECT protocol FROM wiki_server WHERE language='EN' AND version=7 AND encrypted_key='cipher'")
                            .mapTo(String.class)
                            .one())
                    .isEqualTo("MCP");
            assertThat(h.createQuery("SELECT protocol FROM wiki_call WHERE argument='tax'")
                            .mapTo(String.class)
                            .one())
                    .isEqualTo("MCP");
        });
    }

    @Test
    void upgradeKeepsSourcesAndExpensesButQuarantinesOldDrafts(@TempDir Path temp) {
        var ds = new DriverManagerDataSource("jdbc:sqlite:" + temp.resolve("before.db") + "?foreign_keys=on");
        Flyway.configure().dataSource(ds).target("7").load().migrate();
        new ResourceDatabasePopulator(new ClassPathResource("scenarios/upgrade-v7.sql")).execute(ds);

        var migrations = Flyway.configure().dataSource(ds).load();
        migrations.migrate();
        assertThat(migrations.migrate().migrationsExecuted).isZero();

        var db = Jdbi.create(ds);
        var drafts = new JdbiDrafts(db);
        var earlier = new DraftId(UUID.fromString("496f9ae3-e581-4fdc-ad04-c723478119b0"));
        assertThat(drafts.find(earlier)).isEmpty();
        assertThat(drafts.open()).singleElement().satisfies(draft -> {
            assertThat(draft.text().value()).isEqualTo("Current answer");
            assertThat(draft.version()).isZero();
            assertThat(draft.sources())
                    .containsExactly(
                            new Source("First title", "First passage"), new Source("Second title", "Second passage"));
        });
        db.useHandle(h -> {
            assertThat(h.createQuery("PRAGMA foreign_key_check").mapToMap().list())
                    .isEmpty();
            assertThat(h.createQuery("SELECT count(*) FROM draft_source")
                            .mapTo(Integer.class)
                            .one())
                    .isEqualTo(3);
            assertThat(h.createQuery("SELECT mention_id FROM active_ignored_mention")
                            .mapTo(String.class)
                            .list())
                    .containsExactly("1003");
            assertThat(h.createQuery("SELECT text FROM reply_prompt_change")
                            .mapTo(String.class)
                            .one())
                    .isEqualTo("Historic persona");
            assertThat(h.createQuery("SELECT SUM(nano_usd) FROM expense")
                            .mapTo(Long.class)
                            .one())
                    .isEqualTo(123456L);
            assertThat(h.createQuery("SELECT failed_tries FROM mention WHERE x_account_id='unassigned'")
                            .mapTo(Integer.class)
                            .one())
                    .isEqualTo(1);
        });
    }
}
