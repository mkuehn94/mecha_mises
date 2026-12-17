package zone.ancap.mechamises.infrastructure.answering.adapter.out;

import com.x.xdk.XApiException;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Optional;
import org.jdbi.v3.core.Handle;
import org.jdbi.v3.core.Jdbi;
import zone.ancap.mechamises.application.answering.port.in.Operations;
import zone.ancap.mechamises.application.answering.port.out.MentionSource;
import zone.ancap.mechamises.application.answering.port.out.ReadingAllowance;
import zone.ancap.mechamises.application.knowledge.service.QueryContext;
import zone.ancap.mechamises.domain.answering.PostId;

/** Each page and its checkpoint commit together. Only complete windows enter the work queue. */
public record PagedMentions(XMentions x, Jdbi db, JdbiInbox inbox, ReadingAllowance budget, Clock clock, Operations ops)
        implements MentionSource {
    private static final String ACCOUNT = "(SELECT account_id FROM current_bot)";

    private record Window(long id, Optional<PostId> since, String token, Instant end, int size, String start) {}

    @Override
    public boolean isConnected() {
        return x.isConnected();
    }

    @Override
    public void fetch() {
        var policy = ops.current();
        for (int i = 0; i < policy.pagesPerRound() && budget.mayRead(); i++) {
            if (ops.current().stopped() || !ops.current().polling()) return;
            Window window = db.inTransaction(h -> resume(h, policy.pageSize(), policy.maxAgeHours()));
            try {
                var page = ScopedValue.where(QueryContext.POLL, window.id())
                        .call(() ->
                                x.page(window.since(), window.token(), window.end(), window.size(), window.start()));
                db.useTransaction(h -> save(h, window, page));
                if (page.next() == null) return;
            } catch (RuntimeException failure) {
                failed(window, failure);
                throw failure;
            }
        }
    }

    private Window resume(Handle h, int pageSize, int hours) {
        long cutoff = clock.instant().minus(hours, ChronoUnit.HOURS).toEpochMilli();
        closeStaleWindow(h, cutoff);
        h.execute("INSERT OR IGNORE INTO polling_state (x_account_id,since_id) SELECT " + ACCOUNT
                + ",(SELECT id FROM active_mention ORDER BY CAST(id AS INTEGER) DESC LIMIT 1)");
        h.execute("""
            UPDATE polling_state SET since_id=NULL WHERE x_account_id=(SELECT account_id FROM current_bot)
            AND poll_id IS NULL AND since_id IN (
                SELECT id FROM active_mention WHERE COALESCE(created_at, received_at)<=?)
            """, cutoff);
        h.execute(
                "INSERT INTO poll_run(x_account_id, started_at) SELECT x_account_id,? FROM polling_state WHERE x_account_id="
                        + ACCOUNT + " AND poll_id IS NULL",
                clock.millis());
        h.execute(
                "UPDATE polling_state SET poll_id=last_insert_rowid(),started_at=?,page_size=?,lower_bound=? WHERE x_account_id="
                        + ACCOUNT + " AND poll_id IS NULL",
                clock.millis(),
                pageSize,
                x.startOfConnection(hours));
        return h.createQuery("SELECT * FROM polling_state WHERE x_account_id=" + ACCOUNT)
                .map((r, c) -> new Window(
                        r.getLong("poll_id"),
                        Optional.ofNullable(r.getString("since_id")).map(PostId::new),
                        r.getString("next_token"),
                        Instant.ofEpochMilli(r.getLong("started_at"))
                                .truncatedTo(ChronoUnit.SECONDS)
                                .minusSeconds(10),
                        r.getInt("page_size"),
                        r.getString("lower_bound")))
                .one();
    }

    private void closeStaleWindow(Handle h, long cutoff) {
        h.execute("""
            UPDATE poll_run SET error='EXPIRED',finished_at=?
            WHERE id IN (SELECT poll_id FROM polling_state
                WHERE x_account_id=(SELECT account_id FROM current_bot) AND started_at<=?)
            """, clock.millis(), cutoff);
        h.execute("""
            UPDATE polling_state SET poll_id=NULL,started_at=NULL,next_token=NULL,high_watermark=NULL
            WHERE x_account_id=(SELECT account_id FROM current_bot) AND started_at<=?
            """, cutoff);
    }

    private void save(Handle h, Window window, XMentions.Page page) {
        int added = 0;
        for (var item : page.items()) {
            Long created = item.createdAt() == null ? null : item.createdAt().toEpochMilli();
            added += inbox.add(h, item.mention(), created, window.id());
        }
        boolean complete = page.next() == null;
        h.execute(
                "UPDATE poll_run SET pages=pages+1, fetched=fetched+?, inserted=inserted+?, error=NULL, finished_at=? WHERE id=?",
                page.items().size(),
                added,
                complete ? clock.millis() : null,
                window.id());
        h.execute("""
            UPDATE polling_state SET next_token=?,
                high_watermark=(SELECT id FROM active_mention ORDER BY CAST(id AS INTEGER) DESC LIMIT 1)
            WHERE poll_id=?
            """, page.next(), window.id());
        if (complete) {
            h.execute(
                    "UPDATE polling_state SET since_id=high_watermark,poll_id=NULL,started_at=NULL WHERE poll_id=?",
                    window.id());
        }
    }

    private void failed(Window window, RuntimeException failure) {
        db.useTransaction(h -> {
            h.execute(
                    "UPDATE poll_run SET error=? WHERE id=?", failure.getClass().getSimpleName(), window.id());
            if (window.token() != null
                    && failure.getCause() instanceof XApiException api
                    && api.getStatusCode() == 400) {
                h.execute("UPDATE polling_state SET next_token=NULL WHERE poll_id=?", window.id());
            }
        });
    }
}
