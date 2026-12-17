package zone.ancap.mechamises.infrastructure.admin.adapter.out;

import org.jdbi.v3.core.Handle;

/** The transaction freezes both the account and retention policy while the related records are pruned. */
final class ClosedLogs {
    private ClosedLogs() {}

    private static final String CLOSED = """
        CREATE TEMP TABLE closed_log_mentions AS
        SELECT m.id FROM active_mention m
        LEFT JOIN active_draft d ON m.id=d.mention_id
        LEFT JOIN active_ignored_mention i ON m.id=i.mention_id
        WHERE CASE d.status
            WHEN 'posted' THEN d.posted_at
            WHEN 'denied' THEN d.reviewed_at
            WHEN 'expired' THEN d.expired_at
            ELSE CASE WHEN d.id IS NULL THEN i.ignored_at END
        END < :cutoff
        AND m.id NOT IN (SELECT mention_id FROM active_review_case)
        AND m.id NOT IN (SELECT mention_id FROM case_event
            WHERE x_account_id=(SELECT account_id FROM current_bot) AND at>=:cutoff)
        AND m.id NOT IN (SELECT mention_id FROM reply_check WHERE x_account_id=(SELECT account_id FROM current_bot))
        AND NOT EXISTS (SELECT 1 FROM active_processing_step s WHERE s.mention_id=m.id
            AND (s.status='running' OR s.finished_at IS NULL OR s.finished_at>=:cutoff))
        AND (m.poll_id IS NULL OR m.poll_id IN (SELECT id FROM active_poll_run WHERE finished_at<:cutoff))
        """;

    static void remove(Handle h, long cutoff) {
        h.createUpdate(CLOSED).bind("cutoff", cutoff).execute();
        h.execute("CREATE UNIQUE INDEX closed_log_id ON closed_log_mentions(id)");
        // Keep cost records even on SQLite connections without foreign key enforcement.
        h.execute("""
            UPDATE expense SET step_id=NULL WHERE step_id IN
            (SELECT id FROM active_processing_step WHERE mention_id IN (SELECT id FROM closed_log_mentions))
            """);
        h.execute("""
            DELETE FROM processing_step WHERE x_account_id=(SELECT account_id FROM current_bot)
              AND mention_id IN (SELECT id FROM closed_log_mentions)
            """);
        h.execute("""
            UPDATE mention SET poll_id=NULL WHERE x_account_id=(SELECT account_id FROM current_bot)
              AND poll_id IS NOT NULL AND id IN (SELECT id FROM closed_log_mentions)
            """);
        h.execute("""
            DELETE FROM poll_run WHERE x_account_id=(SELECT account_id FROM current_bot) AND finished_at<?
              AND NOT EXISTS (SELECT 1 FROM polling_state WHERE poll_id=poll_run.id)
              AND NOT EXISTS (SELECT 1 FROM processing_step WHERE poll_id=poll_run.id)
              AND NOT EXISTS (SELECT 1 FROM mention WHERE poll_id=poll_run.id)
            """, cutoff);
        h.execute("DROP TABLE temp.closed_log_mentions");
    }
}
