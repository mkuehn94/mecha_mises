package zone.ancap.mechamises.infrastructure.admin.adapter.out;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.jdbi.v3.core.Jdbi;
import org.junit.jupiter.api.Test;
import zone.ancap.mechamises.domain.admin.OverviewPolicy;
import zone.ancap.mechamises.infrastructure.config.TestDatabase;

class ClosedLogsTest {
    private final Jdbi db = TestDatabase.create();
    private final JdbiOverviewSettings settings = new JdbiOverviewSettings(db);
    private final Instant now = Instant.ofEpochMilli(1000).plus(Duration.ofDays(1));

    @Test
    void prunesOnlyClosedLogsAfterExplicitOptInAndKeepsAudit() {
        db.useHandle(h -> {
            h.execute("""
                INSERT INTO poll_run(id,x_account_id,started_at,finished_at) VALUES
                (1,'',1,20),(2,'',1,20),(3,'',1,20),(4,'',1,20),(5,'',1,20),
                (6,'',1,20),(7,'',1,1000),(8,'',1,NULL),(9,'other',1,20),(10,'',1,20)
                """);
            h.execute("""
                INSERT INTO mention(x_account_id,id,author_id,text,language,addresses_bot,received_at,poll_id)
                SELECT x_account_id,id,'a','question','ENGLISH',1,10,id FROM poll_run WHERE id<>10
                """);
            h.execute("""
                INSERT INTO processing_step(id,x_account_id,mention_id,poll_id,name,started_at,finished_at,status,attempt)
                SELECT poll_id,x_account_id,id,poll_id,'wiki',21,22,'done',1 FROM mention
                """);
            h.execute("UPDATE processing_step SET status='running',finished_at=NULL WHERE id=5");
            h.execute("""
                INSERT INTO draft(id,x_account_id,mention_id,text,written_at,status,reviewed_at,posted_at)
                VALUES ('a','','1','ok',23,'posted',24,999),('b','','2','?',23,'approved',24,NULL),
                ('c','','6','?',23,'denied',1000,NULL)
                """);
            h.execute("""
                INSERT INTO ignored_mention(x_account_id,mention_id,author_id,reason,detail,ignored_at)
                VALUES ('','3','a','NO_SOURCE_FOUND','',30),('','5','a','STALE','',30),('other','9','a','STALE','',30)
                """);
            h.execute(
                    "INSERT INTO expense(x_account_id,step_id,category,nano_usd,spent_at) VALUES ('',1,'REPLY',42,21)");
        });
        settings.prune(now);
        assertThat(polls()).hasSize(10);
        settings.save(new OverviewPolicy("", 0, 10, 50, 1), "admin");
        settings.prune(now);
        settings.prune(now);
        assertThat(polls()).containsExactly(2, 3, 4, 5, 6, 7, 8, 9);
        db.useHandle(h -> {
            assertThat(h.createQuery("SELECT id FROM processing_step ORDER BY id")
                            .mapTo(Integer.class)
                            .list())
                    .containsExactly(2, 3, 4, 5, 6, 7, 8, 9);
            assertThat(h.createQuery("SELECT nano_usd FROM expense WHERE step_id IS NULL")
                            .mapTo(Integer.class)
                            .one())
                    .isEqualTo(42);
            assertThat(h.createQuery("SELECT count(*) FROM mention")
                            .mapTo(Integer.class)
                            .one())
                    .isEqualTo(9);
            assertThat(h.createQuery("SELECT count(*) FROM draft")
                            .mapTo(Integer.class)
                            .one())
                    .isEqualTo(3);
        });
    }

    private List<Integer> polls() {
        return db.withHandle(h -> h.createQuery("SELECT id FROM poll_run ORDER BY id")
                .mapTo(Integer.class)
                .list());
    }
}
