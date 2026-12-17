package zone.ancap.mechamises.infrastructure.admin.adapter.out;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import org.jdbi.v3.core.Jdbi;
import org.springframework.stereotype.Component;
import zone.ancap.mechamises.application.admin.port.in.Activity;

@Component
class JdbiActivity implements Activity {
    private static final String ENTRIES = """
        WITH entries AS (
            SELECT m.id, m.author_id, m.text, m.language, m.received_at, m.poll_id, m.failed_tries,
                   s.name, i.reason, CASE
                   WHEN i.mention_id IN (SELECT mention_id FROM active_review_case) THEN 'cases'
                   WHEN i.mention_id IS NOT NULL AND d.status IS NULL THEN 'ignored'
                   WHEN d.status IN ('denied','expired','posted') THEN d.status
                   WHEN s.name='case_review' AND s.status='running' THEN 'cases'
                   WHEN s.name='publish' AND s.status='running' THEN 'sending'
                   WHEN d.status='approved' THEN 'uncertain'
                   WHEN d.status='pending' THEN 'review'
                   WHEN s.status='running' THEN 'working'
                   WHEN s.name='retry' OR s.status='failed' OR m.failed_tries > 0 THEN 'retry'
                   ELSE 'inbox' END AS queue
            FROM active_mention m
            LEFT JOIN active_draft d ON m.id=d.mention_id
            LEFT JOIN active_ignored_mention i ON m.id=i.mention_id
            LEFT JOIN active_processing_step s ON s.id=(
                SELECT id FROM active_processing_step WHERE mention_id=m.id
                ORDER BY started_at DESC, id DESC LIMIT 1
            )
        )
        """;

    private final Jdbi db;

    JdbiActivity(Jdbi db) {
        this.db = db;
    }

    @Override
    public Snapshot snapshot() {
        return db.inTransaction(h -> {
            var counts = h.createQuery(ENTRIES + "SELECT queue, count(*), min(received_at) FROM entries GROUP BY queue")
                    .map((r, ctx) -> new Count(r.getString(1), r.getLong(2), r.getLong(3)))
                    .list();
            var polls = h.createQuery("""
                            SELECT p.*, (SELECT sum(nano_usd) FROM expense e WHERE e.poll_id=p.id
                            AND e.x_account_id=p.x_account_id) AS cost
                            FROM active_poll_run p ORDER BY started_at DESC,id DESC LIMIT (SELECT page_size FROM active_overview_setting)
                            """)
                    .map((r, ctx) -> new Poll(
                            r.getLong("id"),
                            r.getLong("started_at"),
                            nullable(r, "finished_at"),
                            r.getInt("pages"),
                            r.getInt("fetched"),
                            r.getInt("inserted"),
                            r.getString("error"),
                            r.getObject("cost") == null ? null : java.math.BigDecimal.valueOf(r.getLong("cost"), 9)))
                    .list();
            return new Snapshot(counts, polls);
        });
    }

    @Override
    public List<Entry> entries(Filter filter, int size) {
        return db.withHandle(h -> h.createQuery(ENTRIES + """
            SELECT * FROM entries
            WHERE (:queue IS NULL OR :queue='' OR queue=:queue) AND (:author IS NULL OR :author='' OR author_id=:author)
             AND (:poll IS NULL OR poll_id=:poll)
             AND (:from IS NULL OR received_at>=:from) AND (:until IS NULL OR received_at<:until)
            ORDER BY received_at DESC,id DESC LIMIT :limit OFFSET :offset
            """)
                .bind("queue", filter.queue())
                .bind("author", filter.author())
                .bind("poll", filter.poll())
                .bind("from", filter.from())
                .bind("until", filter.until())
                .bind("limit", size + 1)
                .bind("offset", filter.page() == null ? 0 : (long) size * filter.page())
                .map((r, ctx) -> entry(r))
                .list());
    }

    @Override
    public Optional<Entry> mention(String id) {
        return db.withHandle(h -> h.createQuery(ENTRIES + "SELECT * FROM entries WHERE id=:id")
                .bind("id", id)
                .map((r, ctx) -> entry(r))
                .findOne());
    }

    @Override
    public List<Step> steps(String id) {
        return db.withHandle(h -> h.createQuery("""
            SELECT s.*, GROUP_CONCAT(DISTINCT e.model) AS models, SUM(e.nano_usd) AS cost
            FROM active_processing_step s LEFT JOIN expense e ON e.step_id=s.id AND e.x_account_id=s.x_account_id
            WHERE s.mention_id=:id GROUP BY s.id ORDER BY s.started_at, s.id
            """)
                .bind("id", id)
                .map((r, ctx) -> new Step(
                        r.getString("name"),
                        r.getLong("started_at"),
                        nullable(r, "finished_at"),
                        r.getString("status"),
                        r.getString("detail"),
                        r.getInt("attempt"),
                        r.getString("models"),
                        r.getObject("cost") == null ? null : java.math.BigDecimal.valueOf(r.getLong("cost"), 9)))
                .list());
    }

    private static Entry entry(ResultSet r) throws SQLException {
        return new Entry(
                r.getString("id"),
                r.getString("author_id"),
                r.getString("text"),
                r.getString("queue"),
                r.getLong("received_at"),
                nullable(r, "poll_id"),
                r.getString("name"),
                r.getInt("failed_tries"),
                r.getString("reason"),
                r.getString("language"));
    }

    private static Long nullable(ResultSet r, String name) throws SQLException {
        long value = r.getLong(name);
        return r.wasNull() ? null : value;
    }
}
