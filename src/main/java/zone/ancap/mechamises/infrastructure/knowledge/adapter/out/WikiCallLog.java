package zone.ancap.mechamises.infrastructure.knowledge.adapter.out;

import java.time.Instant;
import java.util.List;
import org.jdbi.v3.core.Jdbi;
import zone.ancap.mechamises.application.knowledge.service.QueryContext;
import zone.ancap.mechamises.domain.knowledge.WikiServer;

public record WikiCallLog(Jdbi db) {
    public record Call(
            long id,
            String language,
            String protocol,
            String endpoint,
            String tool,
            String argument,
            Integer maxHits,
            String mentionId,
            boolean test,
            Instant startedAt,
            Long durationMs,
            String status,
            Integer hitCount,
            String result) {}

    long start(WikiServer server, String tool, String argument, Integer maxHits) {
        return db.withHandle(h -> h.createQuery("""
            INSERT INTO wiki_call(x_account_id,mention_id,test,language,protocol,endpoint,tool,argument,max_hits,started_at,status)
            VALUES ((SELECT account_id FROM current_bot),:mention,:test,:lang,:protocol,:url,:tool,:arg,:hits,:at,'RUNNING')
            RETURNING id
            """)
                .bind("mention", QueryContext.MENTION.isBound() ? QueryContext.MENTION.get() : null)
                .bind("test", QueryContext.TEST.orElse(false))
                .bind("lang", server.language().name())
                .bind("protocol", server.protocol().name())
                .bind("url", server.endpoint().toString())
                .bind("tool", tool)
                .bind("arg", argument)
                .bind("hits", maxHits)
                .bind("at", Instant.now().toEpochMilli())
                .mapTo(Long.class)
                .one());
    }

    void finish(long id, String status, Integer count, String result) {
        db.useHandle(h -> h.createUpdate("""
            UPDATE wiki_call SET duration_ms=:at-started_at,status=:status,hit_count=:count,result=:result
            WHERE id=:id
            """)
                .bind("at", Instant.now().toEpochMilli())
                .bind("status", status)
                .bind("count", count)
                .bind("result", result)
                .bind("id", id)
                .execute());
    }

    public List<Call> recent(String mention) {
        return db.withHandle(h -> h.createQuery("""
            SELECT * FROM wiki_call WHERE x_account_id=(SELECT account_id FROM current_bot)
            AND (:mention IS NULL OR mention_id=:mention) ORDER BY id DESC LIMIT 100
            """)
                .bind("mention", mention)
                .map((r, ctx) -> new Call(
                        r.getLong("id"),
                        r.getString("language"),
                        r.getString("protocol"),
                        r.getString("endpoint"),
                        r.getString("tool"),
                        r.getString("argument"),
                        (Integer) r.getObject("max_hits"),
                        r.getString("mention_id"),
                        r.getBoolean("test"),
                        Instant.ofEpochMilli(r.getLong("started_at")),
                        r.getObject("duration_ms") == null ? null : r.getLong("duration_ms"),
                        r.getString("status"),
                        (Integer) r.getObject("hit_count"),
                        r.getString("result")))
                .list());
    }
}
