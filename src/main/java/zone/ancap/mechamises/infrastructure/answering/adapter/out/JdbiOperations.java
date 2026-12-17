package zone.ancap.mechamises.infrastructure.answering.adapter.out;

import java.time.Duration;
import java.util.ConcurrentModificationException;
import org.jdbi.v3.core.Handle;
import org.jdbi.v3.core.Jdbi;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import zone.ancap.mechamises.application.answering.port.in.Operations;
import zone.ancap.mechamises.domain.answering.RunPolicy;

@Component
public record JdbiOperations(
        Jdbi db,
        @Value("${mecha-mises.polling.enabled}") boolean enabled,
        @Value("${mecha-mises.polling.interval}") Duration interval,
        @Value("${mecha-mises.polling.longest-pause}") Duration pause)
        implements Operations {
    public RunPolicy current() {
        return db.withHandle(this::read);
    }

    // Stop and revision are global. Automation never carries over to another account.
    private RunPolicy read(Handle h) {
        return h.createQuery("""
            SELECT bot.account_id, COALESCE(last.version,0),COALESCE(last.stopped,0),
            COALESCE(p.polling,:enabled),COALESCE(p.automatic,0),
            COALESCE(p.interval_seconds,:interval),COALESCE(p.max_pause_seconds,:pause),
            COALESCE(p.page_size,100),COALESCE(p.pages_per_round,5),COALESCE(p.max_age_hours,24),COALESCE(p.check_pages,5)
            FROM current_bot bot LEFT JOIN operations last ON last.version=(SELECT max(version) FROM operations)
            LEFT JOIN operations p ON p.version=(SELECT max(version) FROM operations WHERE account=bot.account_id)
            """)
                .bind("enabled", enabled)
                .bind("interval", interval.toSeconds())
                .bind("pause", pause.toSeconds())
                .map((r, c) -> new RunPolicy(
                        r.getString(1),
                        r.getLong(2),
                        r.getBoolean(4),
                        r.getBoolean(3),
                        r.getBoolean(5),
                        r.getInt(6),
                        r.getInt(7),
                        r.getInt(8),
                        r.getInt(9),
                        r.getInt(10),
                        r.getInt(11)))
                .one();
    }

    public void change(RunPolicy request, String actor) {
        db.useTransaction(h -> {
            var old = read(h);
            if (old.version() != request.version() || !old.account().equals(request.account()))
                throw new ConcurrentModificationException();
            save(h, request, request.stopped(), actor);
        });
    }

    public void stop(String actor) {
        db.useTransaction(h -> save(h, read(h), true, actor));
    }

    private void save(Handle h, RunPolicy p, boolean stopped, String actor) {
        h.execute(
                "INSERT INTO operations VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?)",
                p.version() + 1,
                p.account(),
                p.polling(),
                stopped,
                p.automatic(),
                p.intervalSeconds(),
                p.maxPauseSeconds(),
                p.pageSize(),
                p.pagesPerRound(),
                p.maxAgeHours(),
                p.checkPages(),
                actor,
                System.currentTimeMillis());
    }
}
