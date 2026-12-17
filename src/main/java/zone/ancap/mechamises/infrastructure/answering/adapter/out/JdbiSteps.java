package zone.ancap.mechamises.infrastructure.answering.adapter.out;

import java.time.Clock;
import java.util.function.Supplier;
import org.jdbi.v3.core.Jdbi;
import zone.ancap.mechamises.application.answering.port.out.ProcessingSteps;
import zone.ancap.mechamises.application.knowledge.service.QueryContext;

/** Never hold a SQLite connection during the measured operation. */
public record JdbiSteps(Jdbi db, Clock clock) implements ProcessingSteps {
    public JdbiSteps {
        db.useHandle(h -> h.execute("""
            UPDATE processing_step SET status='failed',finished_at=?,detail='Interrupted by restart'
            WHERE status='running'
            """, clock.millis()));
    }

    public <T> T run(String name, Supplier<T> action) {
        long id = db.withHandle(h -> h.createQuery("""
            INSERT INTO processing_step (x_account_id,mention_id,poll_id,name,started_at,status,attempt)
              SELECT x_account_id,id,poll_id,:name,:at,'running',failed_tries+1
              FROM active_mention WHERE id=:mention RETURNING id
            """)
                .bind("name", name)
                .bind("at", clock.millis())
                .bind("mention", QueryContext.MENTION.get())
                .mapTo(Long.class)
                .one());
        T value;
        try {
            value = ScopedValue.where(QueryContext.STEP, id).call(action::get);
        } catch (RuntimeException failure) {
            finish(id, "failed", failure.getClass().getSimpleName());
            throw failure;
        }
        finish(id, "done", null);
        return value;
    }

    private void finish(long id, String status, String detail) {
        db.useHandle(h -> h.execute(
                "UPDATE processing_step SET status=?, finished_at=?,detail=? WHERE id=?",
                status,
                clock.millis(),
                detail,
                id));
    }
}
