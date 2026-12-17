package zone.ancap.mechamises.infrastructure.answering.adapter.out;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.Map;
import org.jdbi.v3.core.Jdbi;
import org.junit.jupiter.api.Test;
import zone.ancap.mechamises.domain.answering.AuthorId;
import zone.ancap.mechamises.domain.answering.IgnoreReason;
import zone.ancap.mechamises.domain.answering.IgnoredMention;
import zone.ancap.mechamises.domain.answering.PostId;
import zone.ancap.mechamises.infrastructure.config.TestDatabase;

class JdbiIgnoredMentionsTest {

    private final Jdbi jdbi = TestDatabase.create();
    private final JdbiIgnoredMentions ignoredMentions = new JdbiIgnoredMentions(jdbi);

    @Test
    void remembersWhichMentionsWereIgnoredAndWhy() {
        Instant at = Instant.parse("2026-12-17T10:00:00Z");

        ignoredMentions.save(new IgnoredMention(
                new PostId("1001"), new AuthorId("42"), IgnoreReason.LIMIT_REACHED, "DRAFTS_PER_HOUR", at));

        assertThat(ignoredMentions.contains(new PostId("1001"))).isTrue();
        assertThat(ignoredMentions.contains(new PostId("1002"))).isFalse();
        assertThat(storedRow())
                .containsEntry("author_id", "42")
                .containsEntry("reason", "LIMIT_REACHED")
                .containsEntry("detail", "DRAFTS_PER_HOUR")
                .containsEntry("ignored_at", at.toEpochMilli());
    }

    @Test
    void listsTheNewestFirst() {
        Instant at = Instant.parse("2026-12-17T10:00:00Z");
        IgnoredMention older =
                new IgnoredMention(new PostId("1"), new AuthorId("42"), IgnoreReason.NOT_SERIOUS, "fart", at);
        IgnoredMention newer = new IgnoredMention(
                new PostId("2"), new AuthorId("42"), IgnoreReason.GAVE_UP, "Failed", at.plusSeconds(1));
        ignoredMentions.save(older);
        ignoredMentions.save(newer);

        assertThat(ignoredMentions.recent(10)).containsExactly(newer, older);
        assertThat(ignoredMentions.recent(1)).containsExactly(newer);
    }

    private Map<String, Object> storedRow() {
        return jdbi.withHandle(handle ->
                handle.createQuery("SELECT * FROM ignored_mention").mapToMap().one());
    }
}
