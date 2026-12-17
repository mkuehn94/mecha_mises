package zone.ancap.mechamises.infrastructure.admin.adapter.out;

import static org.assertj.core.api.Assertions.assertThat;

import org.jdbi.v3.core.Jdbi;
import org.junit.jupiter.api.Test;
import zone.ancap.mechamises.application.admin.port.in.Activity.*;
import zone.ancap.mechamises.infrastructure.config.TestDatabase;

class JdbiActivityTest {
    private final Jdbi db = TestDatabase.create();
    private final JdbiActivity activity = new JdbiActivity(db);

    @Test
    void sumsOnlyChargesForTheCurrentPoll() {
        db.useHandle(h -> h.execute("INSERT INTO poll_run(id,x_account_id,started_at) VALUES (10,'',100)"));
        var costs = new zone.ancap.mechamises.infrastructure.audit.adapter.out.JdbiExpenses(db);
        var expense = new zone.ancap.mechamises.domain.audit.Expense(
                zone.ancap.mechamises.domain.audit.Category.X_MENTIONS,
                new java.math.BigDecimal("0.001"),
                java.time.Instant.now());
        ScopedValue.where(zone.ancap.mechamises.application.knowledge.service.QueryContext.POLL, 10L)
                .run(() -> {
                    costs.record(expense);
                    costs.record(expense);
                });
        costs.record(expense);
        assertThat(activity.snapshot().polls().getFirst().usd()).isEqualByComparingTo("0.002");
    }

    @Test
    void attributesOnlyExpensesBoundToThisStep() {
        db.useHandle(h -> h.execute("""
            INSERT INTO mention(x_account_id,id,author_id,text,language,addresses_bot,received_at)
            VALUES ('','1','42','One','ENGLISH',1,101)
        """));
        var steps = new zone.ancap.mechamises.infrastructure.answering.adapter.out.JdbiSteps(
                db, java.time.Clock.systemUTC());
        var costs = new zone.ancap.mechamises.infrastructure.audit.adapter.out.JdbiExpenses(db);
        var expense = new zone.ancap.mechamises.domain.audit.Expense(
                zone.ancap.mechamises.domain.audit.Category.REPLY,
                new java.math.BigDecimal("0.001"),
                java.time.Instant.now());
        ScopedValue.where(zone.ancap.mechamises.application.knowledge.service.QueryContext.MENTION, "1")
                .where(zone.ancap.mechamises.application.knowledge.service.QueryContext.MODEL, "local-model")
                .run(() -> steps.run("reply", () -> {
                    costs.record(expense);
                    costs.record(expense);
                    return true;
                }));
        costs.record(expense);
        var step = activity.steps("1").getFirst();
        assertThat(step.models()).isEqualTo("local-model");
        assertThat(step.usd()).isEqualByComparingTo("0.002");
    }

    @Test
    void separatesAccountsAndFiltersByAuthorPollAndTime() {
        db.useHandle(h -> {
            h.execute("INSERT INTO poll_run(id,x_account_id,started_at) VALUES (10,'',100),(11,'other',200)");
            h.execute("""
                INSERT INTO mention(x_account_id,id,author_id,text,language,addresses_bot,received_at,poll_id)
                VALUES ('','1','42','One','ENGLISH',1,101,10),('other','1','42','Other','ENGLISH',1,101,11),
                ('','2','43','Two','ENGLISH',1,102,10)
            """);
            h.execute("""
                INSERT INTO processing_step (x_account_id,mention_id,name,started_at,status,attempt)
                VALUES ('','1','wiki',102,'running',1),('other','1','secret',103,'running',1)
            """);
        });
        var snapshot = activity.snapshot();
        assertThat(snapshot.polls()).extracting(Poll::id).containsExactly(10L);
        assertThat(snapshot.queues()).contains(new Count("working", 1, 101), new Count("inbox", 1, 102));
        var filter = new Filter("working", "42", 10L, 101L, 102L, 0);
        assertThat(activity.entries(filter, 50)).extracting(Entry::text).containsExactly("One");
        assertThat(activity.steps("1")).extracting(Step::name).containsExactly("wiki");
        assertThat(activity.entries(new Filter("", "43", 10L, null, 102L, 0), 50))
                .isEmpty();
    }
}
