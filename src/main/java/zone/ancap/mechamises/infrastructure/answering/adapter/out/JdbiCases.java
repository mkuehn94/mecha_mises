package zone.ancap.mechamises.infrastructure.answering.adapter.out;

import java.math.BigDecimal;
import java.sql.*;
import java.time.*;
import java.util.*;
import org.jdbi.v3.core.Jdbi;
import org.springframework.stereotype.Component;
import zone.ancap.mechamises.application.answering.port.out.Cases;
import zone.ancap.mechamises.application.answering.port.out.Drafts;
import zone.ancap.mechamises.domain.answering.*;
import zone.ancap.mechamises.domain.answering.ReviewCase.*;

@Component
public record JdbiCases(Jdbi db, Drafts drafts) implements Cases {
    @Override
    public List<ReviewCase> open() {
        return db.withHandle(h -> h.createQuery("SELECT * FROM active_review_case ORDER BY ignored_at")
                .map((r, ctx) -> read(r))
                .list());
    }

    @Override
    public ReviewCase get(String mention) {
        return db.withHandle(h -> h.createQuery("SELECT * FROM active_review_case WHERE mention_id=:id")
                .bind("id", mention)
                .map((r, ctx) -> read(r))
                .findOne()
                .orElseThrow(ConcurrentModificationException::new));
    }

    private static ReviewCase read(ResultSet r) throws SQLException {
        return new ReviewCase(
                r.getString("x_account_id"),
                r.getString("mention_id"),
                r.getString("question"),
                r.getString("parent_text"),
                IgnoreReason.valueOf(r.getString("reason")),
                r.getString("detail"),
                Instant.ofEpochMilli(r.getLong("created_at")),
                Instant.ofEpochMilli(r.getLong("ignored_at")),
                r.getInt("revision"),
                Owner.valueOf(r.getString("owner")),
                r.getString("text"));
    }

    @Override
    public List<Event> history(String mention) {
        return db.withHandle(h -> h.createQuery("""
            SELECT * FROM case_event WHERE x_account_id=(SELECT account_id FROM current_bot)
                AND mention_id=:id ORDER BY revision DESC
            """)
                .bind("id", mention)
                .map((r, ctx) -> new Event(
                        r.getInt("revision"),
                        Owner.valueOf(r.getString("owner")),
                        r.getString("text"),
                        r.getString("model"),
                        r.getString("evidence"),
                        r.getString("explanation"),
                        new BigDecimal(r.getString("cost")),
                        r.getString("actor"),
                        Instant.ofEpochMilli(r.getLong("at"))))
                .list());
    }

    @Override
    public Policy policy(IgnoreReason reason) {
        return db.withHandle(h -> h.createQuery("""
            SELECT account_id,p.* FROM current_bot LEFT JOIN case_policy p ON p.x_account_id=account_id
              AND p.reason=:reason ORDER BY p.version DESC LIMIT 1
            """)
                .bind("reason", reason.name())
                .map((r, ctx) -> new Policy(
                        r.getString("account_id"),
                        reason,
                        r.getInt("version"),
                        r.getBoolean("use_model"),
                        r.getBoolean("allow_publish"),
                        new BigDecimal(Objects.requireNonNullElse(r.getString("max_cost"), "0.10")),
                        Objects.requireNonNullElse(
                                r.getString("prompt"),
                                "Verify every claim against the supplied passages. Escalate ambiguity."),
                        Instant.ofEpochMilli(r.getLong("changed_at"))))
                .one());
    }

    @Override
    public void configure(Policy policy, String actor) {
        db.useTransaction(h -> {
            var old = policy(policy.reason());
            if (!old.account().equals(policy.account()) || old.version() != policy.version())
                throw new ConcurrentModificationException();
            h.createUpdate("""
                INSERT INTO case_policy VALUES (:account,:reason,:version,:useModel,:publish,:cost,:prompt,:actor,:at)
                """)
                    .bind("account", policy.account())
                    .bind("reason", policy.reason().name())
                    .bind("version", policy.version() + 1)
                    .bind("useModel", policy.useModel())
                    .bind("publish", policy.allowPublish())
                    .bind("cost", policy.dailyLimit().toPlainString())
                    .bind("prompt", policy.prompt())
                    .bind("actor", actor)
                    .bind("at", Instant.now().toEpochMilli())
                    .execute();
        });
    }

    @Override
    public BigDecimal spent(IgnoreReason reason) {
        return db.withHandle(h -> h
                .createQuery("""
            SELECT cost FROM case_event WHERE x_account_id=(SELECT account_id FROM current_bot) AND at>=:start AND reason=:reason
            """)
                .bind(
                        "start",
                        Instant.now()
                                .truncatedTo(java.time.temporal.ChronoUnit.DAYS)
                                .toEpochMilli())
                .bind("reason", reason.name())
                .mapTo(String.class)
                .list()
                .stream()
                .map(BigDecimal::new)
                .reduce(BigDecimal.ZERO, BigDecimal::add));
    }

    @Override
    public void transition(ReviewCase expected, Event event, Draft draft) {
        db.useTransaction(h -> {
            int rows = h.createUpdate("""
                INSERT INTO case_event(x_account_id,mention_id,revision,owner,text,model,evidence,explanation,cost,actor,at,reason)
                SELECT x_account_id,mention_id,revision+1,:owner,:text,:model,:evidence,:explanation,:cost,:actor,:at,reason
                FROM active_review_case WHERE x_account_id=:account AND mention_id=:mention AND revision=:expected
                """)
                    .bind("owner", event.owner().name())
                    .bind("text", event.text())
                    .bind("model", event.model())
                    .bind("evidence", event.evidence())
                    .bind("explanation", event.explanation())
                    .bind("cost", event.cost().toPlainString())
                    .bind("actor", event.actor())
                    .bind("at", event.at().toEpochMilli())
                    .bind("account", expected.account())
                    .bind("mention", expected.mention())
                    .bind("expected", expected.revision())
                    .execute();
            if (rows != 1) throw new ConcurrentModificationException();
            if (draft != null) {
                drafts.save(draft);
                h.execute(
                        "DELETE FROM ignored_mention WHERE x_account_id=? AND mention_id=?",
                        expected.account(),
                        expected.mention());
            }
        });
    }
}
