package zone.ancap.mechamises.infrastructure.answering.adapter.out;

import java.time.Instant;
import java.util.ConcurrentModificationException;
import java.util.List;
import org.jdbi.v3.core.Jdbi;
import org.springframework.stereotype.Component;
import zone.ancap.mechamises.application.answering.port.out.ReplyChecks;
import zone.ancap.mechamises.domain.answering.CheckPolicy;

@Component
public record JdbiReplyChecks(Jdbi db) implements ReplyChecks {
    @Override
    public CheckPolicy current() {
        return db.withHandle(h -> h.createQuery("""
            SELECT account_id,COALESCE(p.version,0),COALESCE(p.enabled,1),
                COALESCE(p.initial_delay_seconds,60),COALESCE(p.interval_seconds,300),
                COALESCE(p.max_attempts,5),COALESCE(p.page_size,100)
            FROM current_bot LEFT JOIN reply_check_policy p ON p.x_account_id=account_id
            ORDER BY p.version DESC LIMIT 1
            """)
                .map((r, ctx) -> new CheckPolicy(
                        r.getString(1),
                        r.getLong(2),
                        r.getBoolean(3),
                        r.getInt(4),
                        r.getInt(5),
                        r.getInt(6),
                        r.getInt(7)))
                .one());
    }

    @Override
    public void save(CheckPolicy policy, String actor) {
        db.useTransaction(h -> {
            var old = current();
            if (!old.account().equals(policy.account()) || old.version() != policy.version())
                throw new ConcurrentModificationException();
            h.execute(
                    "INSERT INTO reply_check_policy VALUES(?,?,?,?,?,?,?,?,?)",
                    old.account(),
                    old.version() + 1,
                    policy.enabled(),
                    policy.initialDelaySeconds(),
                    policy.intervalSeconds(),
                    policy.maxAttempts(),
                    policy.pageSize(),
                    actor,
                    Instant.now().toEpochMilli());
        });
    }

    @Override
    public List<State> pending() {
        return db.withHandle(h -> h.createQuery("""
            SELECT d.id,COALESCE(s.started_at,d.reviewed_at),COALESCE(s.attempts,0),
                   s.last_check,COALESCE(s.status,'WAITING'),c.next_token IS NOT NULL
            FROM active_draft d LEFT JOIN reply_check_state s ON d.id=s.draft_id
            LEFT JOIN reply_check c ON d.x_account_id=c.x_account_id AND d.mention_id=c.mention_id
            WHERE d.status='approved' ORDER BY COALESCE(s.last_check,s.started_at,d.reviewed_at)
            """)
                .map((r, ctx) -> new State(
                        r.getString(1),
                        Instant.ofEpochMilli(r.getLong(2)),
                        r.getInt(3),
                        r.getObject(4) == null ? null : Instant.ofEpochMilli(r.getLong(4)),
                        Status.valueOf(r.getString(5)),
                        r.getBoolean(6)))
                .list());
    }

    @Override
    public void begin(String draftId, Instant now, boolean automatic) {
        int changed = db.withHandle(h -> h.execute("""
            INSERT INTO reply_check_state(draft_id,started_at,attempts,last_check,status)
            SELECT id,reviewed_at,?,?,'RUNNING' FROM active_draft WHERE status='approved' AND id=?
            ON CONFLICT(draft_id) DO UPDATE SET attempts=attempts+excluded.attempts,
                last_check=excluded.last_check,status='RUNNING'
            """, automatic ? 1 : 0, now.toEpochMilli(), draftId));
        if (changed != 1) throw new ConcurrentModificationException();
    }

    @Override
    public void finish(String draftId, Status status) {
        db.useHandle(h -> h.execute("UPDATE reply_check_state SET status=? WHERE draft_id=?", status.name(), draftId));
    }
}
