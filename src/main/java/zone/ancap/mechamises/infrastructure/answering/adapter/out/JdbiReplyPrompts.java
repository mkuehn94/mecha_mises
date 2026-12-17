package zone.ancap.mechamises.infrastructure.answering.adapter.out;

import java.time.Clock;
import java.time.Instant;
import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;
import org.jdbi.v3.core.Handle;
import org.jdbi.v3.core.Jdbi;
import zone.ancap.mechamises.domain.answering.Operator;

/** Keeps every change an operator makes. The newest one counts; without any, the text from the configuration does. */
public class JdbiReplyPrompts {

    /** Who changed a text, and when. */
    public record Change(String text, Operator by, Instant at) {}

    private final Map<ReplyPrompt, String> originals;
    private final Jdbi jdbi;
    private final Clock clock;

    public JdbiReplyPrompts(Map<ReplyPrompt, String> originals, Jdbi jdbi, Clock clock) {
        this.originals = Map.copyOf(originals);
        this.jdbi = jdbi;
        this.clock = clock;
    }

    /** The text from the configuration, whatever the operator made of it. */
    public String original(ReplyPrompt prompt) {
        return originals.get(prompt);
    }

    public Map<ReplyPrompt, String> current() {
        return jdbi.withHandle(this::current);
    }

    public Optional<Change> lastChange(ReplyPrompt prompt) {
        return jdbi.withHandle(handle -> lastChange(handle, prompt));
    }

    /** Stores the texts that differ from the current ones, all together or none. */
    public void change(Map<ReplyPrompt, String> newTexts, Operator operator) {
        jdbi.useTransaction(handle -> {
            Map<ReplyPrompt, String> oldTexts = current(handle);
            newTexts.forEach((prompt, text) -> {
                if (!text.equals(oldTexts.get(prompt))) {
                    insert(handle, prompt, text, operator);
                }
            });
        });
    }

    private Map<ReplyPrompt, String> current(Handle handle) {
        var texts = new EnumMap<ReplyPrompt, String>(originals);
        texts.replaceAll(
                (prompt, text) -> lastChange(handle, prompt).map(Change::text).orElse(text));
        return texts;
    }

    private static Optional<Change> lastChange(Handle handle, ReplyPrompt prompt) {
        return handle.createQuery("SELECT * FROM reply_prompt_change WHERE name = :name ORDER BY id DESC LIMIT 1")
                .bind("name", prompt.name())
                .map((row, context) -> new Change(
                        row.getString("text"),
                        new Operator(row.getString("changed_by")),
                        Instant.ofEpochMilli(row.getLong("changed_at"))))
                .findOne();
    }

    private void insert(Handle handle, ReplyPrompt prompt, String text, Operator operator) {
        handle.createUpdate("""
                        INSERT INTO reply_prompt_change (name, text, changed_by, changed_at)
                        VALUES (:name, :text, :by, :at)
                        """)
                .bind("name", prompt.name())
                .bind("text", text)
                .bind("by", operator.name())
                .bind("at", clock.millis())
                .execute();
    }
}
