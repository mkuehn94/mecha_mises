package zone.ancap.mechamises.infrastructure.answering.adapter.out;

import java.time.Duration;
import java.time.Instant;
import java.util.ConcurrentModificationException;
import java.util.List;
import org.jdbi.v3.core.Jdbi;
import org.springframework.stereotype.Component;
import zone.ancap.mechamises.application.answering.port.in.Operations;
import zone.ancap.mechamises.application.answering.port.out.Drafts;
import zone.ancap.mechamises.application.answering.port.out.Inbox;
import zone.ancap.mechamises.application.answering.service.AnsweringSettings;
import zone.ancap.mechamises.application.answering.service.HandleMention;
import zone.ancap.mechamises.application.xaccount.service.AccountSession;
import zone.ancap.mechamises.domain.answering.*;

/** Operator actions stop at a pending draft. Keep failed items out of polling throughout inference. */
@Component
public record ManualGeneration(
        Jdbi db,
        Operations operations,
        Inbox inbox,
        Drafts drafts,
        HandleMention handling,
        AnsweringSettings.Provider settings) {
    public record Failure(String account, String id, String text, String detail, int attempts) {}

    public List<Failure> failures(int page) {
        return db.withHandle(h -> h.createQuery("""
            SELECT m.x_account_id,m.id,m.text,i.detail,m.failed_tries
            FROM active_mention m JOIN active_ignored_mention i ON i.mention_id=m.id
            WHERE i.reason='GAVE_UP' AND NOT EXISTS(SELECT 1 FROM active_draft d WHERE d.mention_id=m.id)
            ORDER BY i.ignored_at DESC,m.id LIMIT 50 OFFSET ?
            """)
                .bind(0, Math.max(0L, page - 1L) * 50)
                .map((r, c) -> new Failure(r.getString(1), r.getString(2), r.getString(3), r.getString(4), r.getInt(5)))
                .list());
    }

    public synchronized void regenerate(DraftId id, int version, Operator actor) {
        try (var session = AccountSession.use()) {
            var old = pending(id, version);
            var proposed = propose(old.mention());
            db.useTransaction(h -> {
                eligible(old.mention());
                var current = pending(id, version);
                drafts.save(current.revise(proposed.text(), proposed.sources(), actor, Instant.now()));
                audit(current.mention(), actor, "regenerate");
            });
        }
    }

    public synchronized void reprocess(PostId id, String account, int attempts, Operator actor) {
        try (var session = AccountSession.use()) {
            if (!operations.current().account().equals(account)) throw new ConcurrentModificationException();
            eligible(id);
            int claimed = db.withHandle(h -> h.execute("""
                UPDATE mention SET failed_tries=failed_tries+1
                WHERE x_account_id=? AND id=? AND failed_tries=?
                AND id IN (SELECT mention_id FROM active_ignored_mention WHERE reason='GAVE_UP')
                AND id NOT IN (SELECT mention_id FROM active_draft)
                """, account, id.value(), attempts));
            if (claimed != 1) throw new ConcurrentModificationException();
            var proposed = propose(id);
            db.useTransaction(h -> {
                eligible(id);
                int removed = h.execute("""
                    DELETE FROM ignored_mention WHERE x_account_id=? AND mention_id=? AND reason='GAVE_UP'
                    AND mention_id NOT IN (SELECT mention_id FROM active_draft)
                    """, account, id.value());
                if (removed != 1) throw new ConcurrentModificationException();
                drafts.save(proposed);
                audit(id, actor, "reprocess");
            });
        }
    }

    private Draft pending(DraftId id, int version) {
        Draft draft = drafts.find(id).orElseThrow();
        draft.checkVersion(version);
        if (!(draft.expireIfOverdue(settings.current().reviewPeriod(), Instant.now())
                        .status()
                instanceof Draft.Status.Pending)) throw new ConcurrentModificationException();
        return draft;
    }

    private Draft propose(PostId id) {
        eligible(id);
        return handling.propose(inbox.find(id).orElseThrow());
    }

    private void eligible(PostId id) {
        var policy = operations.current();
        if (policy.stopped()) throw new ConcurrentModificationException("STOPPED");
        long cutoff =
                Instant.now().minus(Duration.ofHours(policy.maxAgeHours())).toEpochMilli();
        boolean allowed = db.withHandle(h -> h.createQuery("""
            SELECT EXISTS (SELECT 1 FROM active_mention m WHERE id=? AND created_at>? AND addresses_bot=1
            AND NOT EXISTS(SELECT 1 FROM opt_out o WHERE o.x_account_id=m.x_account_id AND o.author_id=m.author_id))
            """)
                .bind(0, id.value())
                .bind(1, cutoff)
                .mapTo(Boolean.class)
                .one());
        if (!allowed) throw new ConcurrentModificationException("INELIGIBLE");
    }

    private void audit(PostId id, Operator actor, String action) {
        long now = System.currentTimeMillis();
        db.useHandle(h -> h.execute("""
            INSERT INTO processing_step (x_account_id,mention_id,poll_id,name,started_at,finished_at,status,detail,attempt)
            SELECT x_account_id,id,poll_id,?,?,?,'done',?,MAX(1,failed_tries) FROM active_mention WHERE id=?
            """, action, now, now, actor.name(), id.value()));
    }
}
