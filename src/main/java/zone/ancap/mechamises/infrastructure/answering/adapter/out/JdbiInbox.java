package zone.ancap.mechamises.infrastructure.answering.adapter.out;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Clock;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.jdbi.v3.core.Handle;
import org.jdbi.v3.core.Jdbi;
import zone.ancap.mechamises.application.answering.port.out.FailedTries;
import zone.ancap.mechamises.application.answering.port.out.Inbox;
import zone.ancap.mechamises.domain.answering.AuthorId;
import zone.ancap.mechamises.domain.answering.Language;
import zone.ancap.mechamises.domain.answering.Mention;
import zone.ancap.mechamises.domain.answering.ParentPost;
import zone.ancap.mechamises.domain.answering.PostId;
import zone.ancap.mechamises.domain.answering.PostText;

/** Stores the mentions that were read in the database. */
public class JdbiInbox implements Inbox, FailedTries {

    private static final String ADD = """
            INSERT INTO mention (x_account_id, id, author_id, text, language, parent_id, parent_text, addresses_bot, received_at, created_at, poll_id)
            VALUES ((SELECT account_id FROM current_bot), :id, :author, :text, :language, :parentId, :parentText, :addressesBot, :receivedAt, :createdAt, :pollId)
            ON CONFLICT (x_account_id, id) DO NOTHING
            """;

    private static final String WAITING = """
            SELECT * FROM active_mention
            WHERE (poll_id IS NULL OR poll_id IN (SELECT id FROM active_poll_run WHERE finished_at IS NOT NULL)) AND id NOT IN (SELECT mention_id FROM active_draft)
              AND id NOT IN (SELECT mention_id FROM active_ignored_mention)
            ORDER BY CAST(id AS INTEGER)
            """;

    private final Jdbi jdbi;
    private final Clock clock;

    public JdbiInbox(Jdbi jdbi, Clock clock) {
        this.jdbi = jdbi;
        this.clock = clock;
    }

    /** Adds all mentions or none, so that a crash halfway cannot make the bot overlook the rest. */
    @Override
    public void addAll(Collection<Mention> mentions) {
        jdbi.useTransaction(handle -> mentions.forEach(mention -> add(handle, mention, null, null)));
    }

    int add(Handle handle, Mention mention, Long createdAt, Long pollId) {
        if (zone.ancap.mechamises.domain.answering.ResponseWindow.optsOut(mention)) {
            handle.execute(
                    "INSERT OR IGNORE INTO opt_out SELECT account_id,?,? FROM current_bot",
                    mention.author().value(),
                    clock.millis());
        }
        return handle.createUpdate(ADD)
                .bind("id", mention.id().value())
                .bind("author", mention.author().value())
                .bind("text", mention.text().value())
                .bind("language", mention.language().name())
                .bind(
                        "parentId",
                        mention.parent().map(parent -> parent.id().value()).orElse(null))
                .bind(
                        "parentText",
                        mention.parent().map(parent -> parent.text().value()).orElse(null))
                .bind("addressesBot", mention.addressesBot())
                .bind("receivedAt", clock.millis())
                .bind("createdAt", createdAt)
                .bind("pollId", pollId)
                .execute();
    }

    /** Post ids are numbers that grow over time. As text, 999 would come after 1000. */
    @Override
    public Optional<PostId> newest() {
        return jdbi.withHandle(
                handle -> handle.createQuery("SELECT id FROM active_mention ORDER BY CAST(id AS INTEGER) DESC LIMIT 1")
                        .map((row, context) -> new PostId(row.getString("id")))
                        .findOne());
    }

    @Override
    public Optional<Mention> find(PostId id) {
        return jdbi.withHandle(handle -> handle.createQuery("SELECT * FROM active_mention WHERE id = :id")
                .bind("id", id.value())
                .map((row, context) -> toMention(row))
                .findOne());
    }

    @Override
    public List<Mention> waiting() {
        return jdbi.withHandle(handle -> handle.createQuery(WAITING)
                .map((row, context) -> toMention(row))
                .list());
    }

    @Override
    public int add(PostId mention) {
        return jdbi.withHandle(handle -> handle.createQuery(
                        "UPDATE mention SET failed_tries = failed_tries + 1 WHERE id = :id AND x_account_id=(SELECT account_id FROM current_bot) RETURNING failed_tries")
                .bind("id", mention.value())
                .mapTo(Integer.class)
                .one());
    }

    @Override
    public void defer(PostId mention, String reason) {
        long now = clock.millis();
        jdbi.useHandle(h -> h.execute("""
            INSERT INTO processing_step (x_account_id,mention_id,poll_id,name,started_at,finished_at,status,detail,attempt)
              SELECT x_account_id,id,poll_id,'retry',?,?,'skipped',?,failed_tries+1
              FROM active_mention WHERE id=?
            """, now, now, reason, mention.value()));
    }

    private static Mention toMention(ResultSet row) throws SQLException {
        return new Mention(
                new PostId(row.getString("id")),
                new AuthorId(row.getString("author_id")),
                new PostText(row.getString("text")),
                Language.valueOf(row.getString("language")),
                toParent(row),
                row.getBoolean("addresses_bot"));
    }

    private static Optional<ParentPost> toParent(ResultSet row) throws SQLException {
        String id = row.getString("parent_id");
        return id == null
                ? Optional.empty()
                : Optional.of(new ParentPost(new PostId(id), new PostText(row.getString("parent_text"))));
    }
}
