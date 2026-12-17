package zone.ancap.mechamises.answering.adapter;

import org.jdbi.v3.core.Jdbi;
import zone.ancap.mechamises.answering.application.IgnoredMentions;
import zone.ancap.mechamises.answering.domain.IgnoredMention;
import zone.ancap.mechamises.answering.domain.PostId;

/** Stores ignored mentions in the database. */
public class JdbiIgnoredMentions implements IgnoredMentions {

    private static final String SAVE = """
            INSERT INTO ignored_mention (mention_id, author_id, reason, detail, ignored_at)
            VALUES (:mention, :author, :reason, :detail, :ignoredAt)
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
    public boolean contains(PostId mention) {
        return jdbi.withHandle(handle -> handle.createQuery(
                        "SELECT EXISTS (SELECT 1 FROM ignored_mention WHERE mention_id = :mention)")
                .bind("mention", mention.value())
                .mapTo(Boolean.class)
                .one());
    }
}
