package zone.ancap.mechamises.infrastructure.answering.adapter.out;

import java.time.Clock;
import java.time.Duration;
import org.jdbi.v3.core.Jdbi;
import zone.ancap.mechamises.application.answering.port.in.Operations;
import zone.ancap.mechamises.application.xaccount.service.AccountSession;

/** Close stale work while retaining approved drafts for reconciliation. */
public record JdbiQueueExpiry(Jdbi db, Operations operations, Clock clock) implements Runnable {
    @Override
    public void run() {
        try (var session = AccountSession.use()) {
            var now = clock.instant();
            var cutoff = now.minus(Duration.ofHours(operations.current().maxAgeHours()));
            db.useTransaction(h -> {
                h.execute("""
                    INSERT INTO ignored_mention (x_account_id,mention_id,author_id,reason,detail,ignored_at)
                    SELECT x_account_id,id,author_id,'EXPIRED','EXPIRED',? FROM active_mention
                    WHERE COALESCE(created_at,received_at)<=?
                      AND id NOT IN (SELECT mention_id FROM active_draft)
                      AND id NOT IN (SELECT mention_id FROM active_ignored_mention)
                      AND id NOT IN (SELECT mention_id FROM active_processing_step WHERE status='running')
                    """, now.toEpochMilli(), cutoff.toEpochMilli());
                h.execute("""
                    UPDATE draft SET status='expired',expired_at=?
                    WHERE status='pending' AND x_account_id=(SELECT account_id FROM current_bot)
                      AND mention_id IN (SELECT id FROM active_mention WHERE COALESCE(created_at,received_at)<=?)
                    """, now.toEpochMilli(), cutoff.toEpochMilli());
                h.execute("""
                    INSERT INTO case_event(x_account_id,mention_id,revision,owner,text,evidence,explanation,cost,actor,at,reason)
                    SELECT x_account_id,mention_id,revision+1,'DENIED',text,'','EXPIRED','0','system',?,reason
                    FROM active_review_case WHERE created_at<=?
                    """, now.toEpochMilli(), cutoff.toEpochMilli());
            });
        }
    }
}
