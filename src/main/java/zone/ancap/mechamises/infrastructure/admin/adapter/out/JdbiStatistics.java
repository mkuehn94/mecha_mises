package zone.ancap.mechamises.infrastructure.admin.adapter.out;

import java.util.*;
import org.jdbi.v3.core.Handle;
import org.jdbi.v3.core.Jdbi;
import org.springframework.stereotype.Component;
import zone.ancap.mechamises.application.admin.port.in.Statistics;

@Component
class JdbiStatistics implements Statistics {
    private static final String INTERVALS = """
        WITH RECURSIVE ticks(start, stop) AS (
           SELECT :start, min(:start+:width,:stop)
           UNION ALL SELECT stop, min(stop+:width,:stop) FROM ticks WHERE stop<:stop
        )
        """;

    private final Jdbi db;

    JdbiStatistics(Jdbi db) {
        this.db = db;
    }

    @Override
    public Map<String, Chart> charts(Range range) {
        return db.inTransaction(h -> {
            Map<String, Chart> result = new LinkedHashMap<>();
            result.put("mentions", chart(h, range, "count", """
                SELECT t.start,
                  (SELECT count(*) FROM active_mention WHERE received_at>=t.start AND received_at<t.stop) AS received,
                  (SELECT count(*) FROM active_ignored_mention WHERE ignored_at>=t.start AND ignored_at<t.stop) AS ignored
                FROM ticks t
                """));
            result.put("queues", chart(h, range, "count", """
                SELECT t.start,
                  (SELECT count(*) FROM active_mention m
                    LEFT JOIN active_ignored_mention i ON i.mention_id=m.id
                    LEFT JOIN active_draft d ON d.mention_id=m.id
                    WHERE m.received_at<t.stop AND coalesce(i.ignored_at,d.written_at,t.stop)>=t.stop) AS waiting,
                  (SELECT count(*) FROM active_draft
                    WHERE written_at<t.stop AND coalesce(reviewed_at,expired_at,t.stop)>=t.stop) AS review
                FROM ticks t
                """));
            result.put("answers", chart(h, range, "count", """
                SELECT t.start,
                  (SELECT count(*) FROM active_draft WHERE written_at>=t.start AND written_at<t.stop) AS written,
                  (SELECT count(*) FROM active_draft WHERE posted_at>=t.start AND posted_at<t.stop) AS posted,
                  (SELECT count(*) FROM active_draft WHERE status='denied' AND reviewed_at>=t.start AND reviewed_at<t.stop) AS denied,
                  (SELECT count(*) FROM active_draft WHERE expired_at>=t.start AND expired_at<t.stop) AS expired
                FROM ticks t
                """));
            result.put("latency", chart(h, range, "ms", latency()));
            result.put("wiki", chart(h, range, "count", """
                SELECT t.start, count(*) FILTER(WHERE language='DE') AS de,
                  count(*) FILTER(WHERE language='EN') AS en,
                  count(*) FILTER(WHERE status='OK' AND hit_count=0) AS empty,
                  count(*) FILTER(WHERE status IN ('ERROR','INDEXING')) AS errors
                FROM ticks t LEFT JOIN wiki_call w
                  ON w.x_account_id=(SELECT account_id FROM current_bot) AND w.test=0 AND w.tool='wiki_search'
                  AND w.started_at>=t.start AND w.started_at<t.stop GROUP BY t.start
                """));
            result.put("costs", chart(h, range, "USD", """
                SELECT t.start,
                  coalesce(sum(nano_usd) FILTER(WHERE substr(category,1,2)='X_'),0)/1e9 AS x,
                  coalesce(sum(nano_usd) FILTER(WHERE substr(category,1,2)<>'X_'),0)/1e9 AS model
                FROM ticks t LEFT JOIN expense e
                  ON e.x_account_id=(SELECT account_id FROM current_bot)
                  AND e.spent_at>=t.start AND e.spent_at<t.stop GROUP BY t.start
                """));
            long first = h.createQuery("""
                SELECT min(event) FROM (
                    SELECT min(started_at) AS event FROM active_poll_run
                    UNION ALL SELECT min(received_at) FROM active_mention
                    UNION ALL SELECT min(spent_at) FROM expense WHERE x_account_id=(SELECT account_id FROM current_bot)
                    UNION ALL SELECT min(started_at) FROM wiki_call WHERE test=0 AND x_account_id=(SELECT account_id FROM current_bot)
                )
                """).mapTo(Long.class).findOne().orElse(range.until());
            for (var chart : result.values()) {
                for (var values : chart.values().values()) {
                    for (int i = 0; i < values.size() && range.from() + (i + 1) * range.width() <= first; i++)
                        values.set(i, null);
                }
            }
            return result;
        });
    }

    private static String latency() {
        return """
            , times AS (
              SELECT t.start, d.written_at-m.received_at AS delay,
                row_number() OVER (PARTITION BY t.start ORDER BY d.written_at-m.received_at) AS position,
                count(*) OVER (PARTITION BY t.start) AS total
              FROM ticks t JOIN active_draft d ON d.written_at>=t.start AND d.written_at<t.stop
              JOIN active_mention m ON m.id=d.mention_id
            )
            SELECT t.start,
              avg(delay) FILTER (WHERE position IN ((total+1)/2,(total+2)/2)) AS median,
              max(delay) FILTER (WHERE position=(95*total+99)/100) AS p95,
              (SELECT avg(reviewed_at-written_at) FROM active_draft WHERE reviewed_at>=t.start AND reviewed_at<t.stop) AS reviewTime
            FROM ticks t LEFT JOIN times s ON t.start=s.start GROUP BY t.start
            """;
    }

    private static Chart chart(Handle h, Range range, String unit, String query) {
        Map<String, List<Double>> values = new LinkedHashMap<>();
        h.createQuery(INTERVALS + query + " ORDER BY t.start")
                .bind("start", range.from())
                .bind("stop", range.until())
                .bind("width", range.width())
                .map((row, context) -> {
                    var fields = row.getMetaData();
                    for (int index = 2; index <= fields.getColumnCount(); index++) {
                        var series = values.computeIfAbsent(fields.getColumnLabel(index), k -> new ArrayList<>());
                        double value = row.getDouble(index);
                        series.add(row.wasNull() ? null : value);
                    }
                    return row.getLong(1);
                })
                .list();
        return new Chart(unit, values);
    }
}
