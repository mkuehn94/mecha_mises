package zone.ancap.mechamises.infrastructure.answering.adapter.out;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ConcurrentModificationException;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.UUID;
import org.jdbi.v3.core.Handle;
import org.jdbi.v3.core.Jdbi;
import org.springframework.stereotype.Repository;
import zone.ancap.mechamises.application.answering.service.AnsweringSettings;
import zone.ancap.mechamises.application.answering.service.Exchange;
import zone.ancap.mechamises.application.answering.service.SimulateMention;
import zone.ancap.mechamises.application.answering.service.SimulateMention.Result;
import zone.ancap.mechamises.domain.answering.IgnoreReason;
import zone.ancap.mechamises.domain.answering.Language;
import zone.ancap.mechamises.domain.answering.Mention;
import zone.ancap.mechamises.domain.answering.ParentPost;
import zone.ancap.mechamises.domain.answering.PostId;
import zone.ancap.mechamises.domain.answering.Source;

@Repository
public class ChatHistory {
    private final Jdbi db;
    private final AnsweringSettings.Provider settings;

    public ChatHistory(Jdbi db, AnsweringSettings.Provider settings) {
        this.db = db;
        this.settings = settings;
    }

    public record Conversation(String id, boolean automatic, Instant created) {}

    public record Step(String name, String status, Long duration) {}

    public record Charge(String task, String model, BigDecimal usd) {}

    public record Search(String protocol, String tool, String argument, String status) {}

    public record Message(
            String id,
            String question,
            String language,
            String parent,
            String status,
            String answer,
            String reason,
            List<Source> sources,
            List<Step> steps,
            List<Charge> charges,
            List<Search> searches) {}

    public String create(String owner, boolean automatic) {
        String id = UUID.randomUUID().toString();
        db.useHandle(h -> h.execute(
                "INSERT INTO test_chat(id,owner,automatic,created_at) VALUES (?,?,?,?)",
                id,
                owner,
                automatic,
                System.currentTimeMillis()));
        return id;
    }

    public List<Conversation> conversations(String owner) {
        return db.withHandle(h -> h.createQuery("SELECT * FROM test_chat WHERE owner=:owner ORDER BY created_at DESC")
                .bind("owner", owner)
                .map((r, c) -> new Conversation(
                        r.getString("id"), r.getBoolean("automatic"), Instant.ofEpochMilli(r.getLong("created_at"))))
                .list());
    }

    public Conversation require(String owner, String id) {
        return conversations(owner).stream()
                .filter(c -> c.id.equals(id))
                .findFirst()
                .orElseThrow();
    }

    /** Unlike on X, the parent of a test question holds the whole conversation that led to it. */
    public Optional<ParentPost> parent(Conversation chat, String parentId) {
        if (parentId == null || parentId.isBlank()) return Optional.empty();
        List<Exchange> newestFirst = conversationUpTo(chat, parentId);
        if (newestFirst.isEmpty()) throw new NoSuchElementException();
        int maxLength = settings.current().triage().mostCharacters();
        return Optional.of(new ParentPost(new PostId(parentId), Exchange.transcript(newestFirst, maxLength)));
    }

    private List<Exchange> conversationUpTo(Conversation chat, String messageId) {
        return db.withHandle(h -> h.createQuery("""
            WITH RECURSIVE thread(parent_id, question, answer, age) AS (
                SELECT parent_id, question, answer, 0 FROM test_message
                WHERE chat_id=:chat AND id=:message AND status='answered'
                UNION ALL
                SELECT m.parent_id, m.question, m.answer, age + 1 FROM test_message m
                JOIN thread ON m.id=thread.parent_id AND m.chat_id=:chat
            )
            SELECT question, answer FROM thread ORDER BY age
            """)
                .bind("chat", chat.id)
                .bind("message", messageId)
                .map((r, c) -> new Exchange(r.getString("question"), r.getString("answer")))
                .list());
    }

    public void start(Conversation chat, Mention mention) {
        db.useHandle(h -> h.createUpdate("""
            INSERT INTO test_message(id,chat_id,question,language,parent_id,started_at,status)
            VALUES(:id,:chat,:question,:language,:parent,:now,'running')
            """)
                .bind("id", mention.id().value())
                .bind("chat", chat.id)
                .bind("question", mention.text().value())
                .bind("language", mention.language().name())
                .bind("parent", mention.parent().map(p -> p.id().value()).orElse(null))
                .bind("now", System.currentTimeMillis())
                .execute());
    }

    record Flagged(Mention mention, IgnoreReason reason, String detail) {}

    Flagged claim(Conversation chat, String id) {
        return db.inTransaction(h -> {
            int claimed = h.execute(
                    "UPDATE test_message SET status='running' WHERE chat_id=? AND id=? AND status='review'",
                    chat.id,
                    id);
            if (claimed != 1) throw new ConcurrentModificationException();
            return h.createQuery("SELECT question,language,parent_id,reason FROM test_message WHERE id=?")
                    .bind(0, id)
                    .map((row, ctx) -> {
                        String[] parts = row.getString("reason").split(" · ", 3);
                        var mention = SimulateMention.mention(
                                id,
                                chat.id,
                                row.getString("question"),
                                Optional.of(Language.valueOf(row.getString("language"))),
                                parent(chat, row.getString("parent_id")));
                        return new Flagged(mention, IgnoreReason.valueOf(parts[0]), parts[1]);
                    })
                    .one();
        });
    }

    public void finish(String id, Result result) {
        db.useTransaction(h -> {
            h.execute(
                    "UPDATE test_message SET status=?,answer=?,reason=? WHERE id=? AND status='running'",
                    result.status(),
                    result.text(),
                    result.reason(),
                    id);
            h.execute("DELETE FROM test_source WHERE message_id=?", id);
            for (Source source : result.sources()) {
                h.execute(
                        "INSERT INTO test_source(message_id,title,passage) VALUES(?,?,?)",
                        id,
                        source.title(),
                        source.passage());
            }
        });
    }

    public void decide(Conversation chat, String id, String answer) {
        int changed = db.withHandle(h -> h.execute("""
            UPDATE test_message SET status=?,answer=?
            WHERE chat_id=? AND id=? AND status IN ('pending','review')
            """, answer == null ? "denied" : "answered", answer, chat.id, id));
        if (changed != 1) throw new ConcurrentModificationException();
    }

    public List<Message> messages(Conversation chat) {
        return db.withHandle(h -> h.createQuery(
                        "SELECT * FROM test_message WHERE chat_id=:chat ORDER BY started_at,rowid")
                .bind("chat", chat.id)
                .map((r, c) -> {
                    String id = r.getString("id");
                    return new Message(
                            id,
                            r.getString("question"),
                            r.getString("language"),
                            r.getString("parent_id"),
                            r.getString("status"),
                            r.getString("answer"),
                            r.getString("reason"),
                            sources(h, id),
                            steps(h, id),
                            charges(h, id),
                            searches(h, id));
                })
                .list());
    }

    private static List<Source> sources(Handle h, String id) {
        return h.createQuery("SELECT title,passage FROM test_source WHERE message_id=:id ORDER BY rowid")
                .bind("id", id)
                .map((r, c) -> new Source(r.getString(1), r.getString(2)))
                .list();
    }

    private static List<Step> steps(Handle h, String id) {
        return h.createQuery("SELECT name,status,duration_ms FROM test_step WHERE message_id=:id ORDER BY id")
                .bind("id", id)
                .map((r, c) -> new Step(r.getString(1), r.getString(2), r.getObject(3) == null ? null : r.getLong(3)))
                .list();
    }

    private static List<Charge> charges(Handle h, String id) {
        return h.createQuery("SELECT category,model,nano_usd FROM expense WHERE test_mention_id=:id ORDER BY id")
                .bind("id", id)
                .map((r, c) -> new Charge(r.getString(1), r.getString(2), BigDecimal.valueOf(r.getLong(3), 9)))
                .list();
    }

    private static List<Search> searches(Handle h, String id) {
        return h.createQuery(
                        "SELECT protocol,tool,argument,status FROM wiki_call WHERE mention_id=:id AND test=1 ORDER BY id")
                .bind("id", id)
                .map((r, c) -> new Search(r.getString(1), r.getString(2), r.getString(3), r.getString(4)))
                .list();
    }
}
