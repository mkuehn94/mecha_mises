package zone.ancap.mechamises.infrastructure.answering.adapter.out;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.*;
import org.junit.jupiter.api.Test;
import zone.ancap.mechamises.infrastructure.config.TestDatabase;

class JdbiQueueExpiryTest {
    @Test
    void closesStaleCasesAndDraftsOnceButPreservesUncertainSendsAndOtherAccounts() {
        var db = TestDatabase.create();
        var clock = Clock.fixed(Instant.ofEpochMilli(86400001), ZoneOffset.UTC);
        var ops = new JdbiOperations(db, true, Duration.ofMinutes(1), Duration.ofHours(1));
        var expiry = new JdbiQueueExpiry(db, ops, clock);
        db.useHandle(h -> {
            h.execute("INSERT INTO x_connection VALUES (1,'71','u','a','b',1,1)");
            for (int id = 1; id <= 5; id++) {
                h.execute(
                        "INSERT INTO mention (x_account_id,id,author_id,text,language,addresses_bot,received_at,created_at) VALUES ('71',?,'42','Hi','ENGLISH',1,500,?)",
                        id,
                        id == 4 ? 2 : 1);
            }
            h.execute("INSERT INTO ignored_mention VALUES ('71','1','42','NO_SOURCE_FOUND','test',500)");
            h.execute("""
              INSERT INTO draft(x_account_id,id,mention_id,text,written_at,status) VALUES
              ('71','a','2','hi',500,'pending'),('71','b','3','hi',500,'approved'),
              ('71','c','4','hi',500,'pending'),('72','d','2','hi',500,'pending')
              """);
        });
        expiry.run();
        expiry.run();
        db.useHandle(h -> {
            assertThat(h.createQuery("SELECT mention_id FROM active_ignored_mention WHERE reason='EXPIRED'")
                            .mapTo(String.class)
                            .list())
                    .containsExactly("5");
            assertThat(h.createQuery("SELECT status FROM draft ORDER BY id")
                            .mapTo(String.class)
                            .list())
                    .containsExactly("expired", "approved", "pending", "pending");
            assertThat(h.createQuery("SELECT explanation FROM case_event")
                            .mapTo(String.class)
                            .one())
                    .isEqualTo("EXPIRED");
            assertThat(h.createQuery("SELECT count(*) FROM active_review_case")
                            .mapTo(Integer.class)
                            .one())
                    .isZero();
        });
    }
}
