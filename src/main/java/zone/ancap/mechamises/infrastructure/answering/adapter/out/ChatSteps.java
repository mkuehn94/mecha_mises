package zone.ancap.mechamises.infrastructure.answering.adapter.out;

import java.util.function.Supplier;
import org.jdbi.v3.core.Jdbi;
import zone.ancap.mechamises.application.answering.port.in.Operations;
import zone.ancap.mechamises.application.answering.port.out.ProcessingSteps;
import zone.ancap.mechamises.application.answering.service.ServiceUnavailableException;

public record ChatSteps(Jdbi db, String messageId, Operations operations) implements ProcessingSteps {
    @Override
    public <T> T run(String name, Supplier<T> action) {
        if (operations.current().stopped()) throw new ServiceUnavailableException("stopped", null);
        long now = System.currentTimeMillis();
        long step = db.withHandle(h -> h.createQuery("""
            INSERT INTO test_step(message_id,name,started_at,status) VALUES(:message,:name,:at,'running')
            RETURNING id
            """)
                .bind("message", messageId)
                .bind("name", name)
                .bind("at", now)
                .mapTo(Long.class)
                .one());
        try {
            T result = action.get();
            finish(step, "done", now);
            return result;
        } catch (RuntimeException e) {
            finish(step, "failed", now);
            throw e;
        }
    }

    private void finish(long id, String status, long start) {
        db.useHandle(h -> h.execute(
                "UPDATE test_step SET status=?,duration_ms=? WHERE id=?",
                status,
                System.currentTimeMillis() - start,
                id));
    }
}
