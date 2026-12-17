package zone.ancap.mechamises.infrastructure.answering.adapter.out;

import java.time.Instant;
import java.util.Optional;
import org.jdbi.v3.core.Jdbi;
import zone.ancap.mechamises.application.answering.port.out.DraftAllowance;
import zone.ancap.mechamises.application.audit.port.out.Expenses;
import zone.ancap.mechamises.domain.answering.AuthorId;
import zone.ancap.mechamises.domain.audit.Provider;
import zone.ancap.mechamises.domain.policy.Limit;
import zone.ancap.mechamises.domain.policy.Limits;
import zone.ancap.mechamises.domain.policy.Period;
import zone.ancap.mechamises.domain.policy.Usage;
import zone.ancap.mechamises.domain.policy.Usd;

/** Only inference spend is shared. Each simulated conversation has its own author. */
public record ChatAllowance(Jdbi db, Expenses expenses, Limits limits) implements DraftAllowance {
    public Optional<String> limitReachedFor(AuthorId author) {
        Instant now = Instant.now();
        Instant today = Period.DAY.startOf(now);
        var inference = new Usd(expenses.spentSince(today, Provider.INFERENCE));
        Usage usage = db.withHandle(h -> h.createQuery("""
            SELECT count(*) FILTER(WHERE answer IS NOT NULL AND started_at>=:hour),
                count(*) FILTER(WHERE answer IS NOT NULL AND started_at>=:today),
                count(*) FILTER(WHERE chat_id=:author AND started_at>=:today AND status NOT IN ('running','ignored')),
                max(started_at) FILTER(WHERE chat_id=:author AND answer IS NOT NULL),
                count(*) FILTER(WHERE status='pending')
            FROM test_message
            """)
                .bind("hour", Period.HOUR.startOf(now).toEpochMilli())
                .bind("today", today.toEpochMilli())
                .bind("author", author.value())
                .map((r, c) -> new Usage(
                        r.getInt(1),
                        r.getInt(2),
                        r.getInt(3),
                        r.getObject(4) == null ? Optional.empty() : Optional.of(Instant.ofEpochMilli(r.getLong(4))),
                        r.getInt(5),
                        inference,
                        Usd.of("0")))
                .one());
        return limits.reachedBy(usage, now)
                .filter(limit -> limit != Limit.X_BUDGET)
                .map(Limit::name);
    }
}
