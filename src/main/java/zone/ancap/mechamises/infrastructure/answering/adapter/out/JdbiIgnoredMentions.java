package zone.ancap.mechamises.infrastructure.answering.adapter.out;

import java.time.Instant;
import java.util.List;
import org.jdbi.v3.core.Jdbi;
import zone.ancap.mechamises.application.answering.port.out.IgnoredMentions;
import zone.ancap.mechamises.domain.answering.AuthorId;
import zone.ancap.mechamises.domain.answering.IgnoreReason;
import zone.ancap.mechamises.domain.answering.IgnoredMention;
import zone.ancap.mechamises.domain.answering.PostId;

/** Stores ignored mentions in the database. */
public class JdbiIgnoredMentions implements IgnoredMentions {

    private static final String SAVE = """
            INSERT INTO ignored_mention (x_account_id, mention_id, author_id, reason, detail, ignored_at)
            VALUES ((SELECT account_id FROM current_bot), :mention, :author, :reason, :detail, :ignoredAt)
            """;

    private final Jdbi jdbi;

    public JdbiIgnoredMentions(Jdbi jdbi) {
        this.jdbi = jdbi;
    }

    @Override
    public void save(IgnoredMention ignored) {
        jdbi.useHandle(handle -> handle.createUpdate(SAVE)
                .bind("mention", ignored.mention().value())
                .bind("author", ignored.author().value())
                .bind("reason", ignored.reason().name())
                .bind("detail", ignored.detail())
                .bind("ignoredAt", ignored.at().toEpochMilli())
                .execute());
    }

    @Override
    public List<IgnoredMention> recent(int most) {
        return jdbi.withHandle(handle -> handle.createQuery(
                        "SELECT * FROM active_ignored_mention ORDER BY ignored_at DESC LIMIT :most")
                .bind("most", most)
                .map((row, context) -> new IgnoredMention(
                        new PostId(row.getString("mention_id")),
                        new AuthorId(row.getString("author_id")),
                        IgnoreReason.valueOf(row.getString("reason")),
                        row.getString("detail"),
                        Instant.ofEpochMilli(row.getLong("ignored_at"))))
                .list());
    }

    @Override
    public boolean contains(PostId mention) {
        return jdbi.withHandle(handle -> handle.createQuery(
                        "SELECT EXISTS (SELECT 1 FROM active_ignored_mention WHERE mention_id = :mention)")
                .bind("mention", mention.value())
                .mapTo(Boolean.class)
                .one());
    }
}
