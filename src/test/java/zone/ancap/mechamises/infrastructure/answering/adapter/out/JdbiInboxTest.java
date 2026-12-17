package zone.ancap.mechamises.infrastructure.answering.adapter.out;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.jdbi.v3.core.Jdbi;
import org.junit.jupiter.api.Test;
import zone.ancap.mechamises.domain.answering.AuthorId;
import zone.ancap.mechamises.domain.answering.Draft;
import zone.ancap.mechamises.domain.answering.DraftId;
import zone.ancap.mechamises.domain.answering.IgnoreReason;
import zone.ancap.mechamises.domain.answering.IgnoredMention;
import zone.ancap.mechamises.domain.answering.Language;
import zone.ancap.mechamises.domain.answering.Mention;
import zone.ancap.mechamises.domain.answering.ParentPost;
import zone.ancap.mechamises.domain.answering.PostId;
import zone.ancap.mechamises.domain.answering.PostText;
import zone.ancap.mechamises.domain.answering.ReplyText;
import zone.ancap.mechamises.infrastructure.config.TestDatabase;

class JdbiInboxTest {

    private static final Instant NOW = Instant.parse("2026-12-17T10:00:00Z");
    private static final AuthorId AUTHOR = new AuthorId("42");

    private final Jdbi jdbi = TestDatabase.create();
    private final JdbiInbox inbox = new JdbiInbox(jdbi, Clock.systemUTC());

    @Test
    void remembersMentionsCompletely() {
        Mention bare = mention("1001", Optional.empty());
        Mention reply = mention("1002", Optional.of(new ParentPost(new PostId("900"), new PostText("Steuern"))));

        inbox.addAll(List.of(bare, reply));

        assertThat(inbox.waiting()).containsExactly(bare, reply);
    }

    @Test
    void remembersThatXAddedTheTagByItself() {
        Mention taggedByX =
                new Mention(new PostId("1"), AUTHOR, new PostText("?"), Language.ENGLISH, Optional.empty(), false);

        inbox.addAll(List.of(taggedByX));

        assertThat(inbox.waiting()).containsExactly(taggedByX);
    }

    @Test
    void findsAMentionById() {
        Mention mention = mention("1001", Optional.empty());
        inbox.addAll(List.of(mention));

        assertThat(inbox.find(new PostId("1001"))).contains(mention);
        assertThat(inbox.find(new PostId("1002"))).isEmpty();
    }

    @Test
    void defersWithoutForfeitingAttempts() {
        Mention post = mention("1", Optional.empty());
        inbox.addAll(List.of(post));
        inbox.defer(post.id(), "AUTHOR_LIMIT");
        assertThat(inbox.waiting()).containsExactly(post);
        assertThat(inbox.add(post.id())).isEqualTo(1);
        String reason = jdbi.withHandle(
                h -> h.createQuery("SELECT detail FROM active_processing_step WHERE name='retry' AND status='skipped'")
                        .mapTo(String.class)
                        .one());
        assertThat(reason).isEqualTo("AUTHOR_LIMIT");
    }

    @Test
    void countsFailedTriesPerMention() {
        inbox.addAll(List.of(mention("1", Optional.empty()), mention("2", Optional.empty())));

        assertThat(inbox.add(new PostId("1"))).isEqualTo(1);
        assertThat(inbox.add(new PostId("1"))).isEqualTo(2);
        assertThat(inbox.add(new PostId("2"))).isEqualTo(1);
    }

    @Test
    void knowsTheNewestMentionByNumberNotByText() {
        assertThat(inbox.newest()).isEmpty();

        inbox.addAll(List.of(mention("1000", Optional.empty()), mention("999", Optional.empty())));

        assertThat(inbox.newest()).contains(new PostId("1000"));
    }

    @Test
    void offersTheOldestMentionFirst() {
        inbox.addAll(List.of(mention("1000", Optional.empty()), mention("999", Optional.empty())));

        assertThat(inbox.waiting()).extracting(mention -> mention.id().value()).containsExactly("999", "1000");
    }

    @Test
    void keepsAMentionItAlreadyHas() {
        Mention mention = mention("1001", Optional.empty());

        inbox.addAll(List.of(mention));
        inbox.addAll(List.of(mention));

        assertThat(inbox.waiting()).containsExactly(mention);
    }

    @Test
    void offersOnlyMentionsWithoutAnOutcome() {
        inbox.addAll(List.of(
                mention("1", Optional.empty()), mention("2", Optional.empty()), mention("3", Optional.empty())));
        new JdbiDrafts(jdbi)
                .save(Draft.write(
                        new DraftId(UUID.randomUUID()), new PostId("1"), new ReplyText("Yes."), List.of(), NOW));
        new JdbiIgnoredMentions(jdbi)
                .save(new IgnoredMention(new PostId("2"), AUTHOR, IgnoreReason.NOT_SERIOUS, "x", NOW));

        assertThat(inbox.waiting()).extracting(mention -> mention.id().value()).containsExactly("3");
    }

    @Test
    void isolatesTheSamePostAcrossConnections() {
        var drafts = new JdbiDrafts(jdbi);
        var original = mention("1001", Optional.empty());
        var draft = Draft.write(new DraftId(UUID.randomUUID()), original.id(), new ReplyText("First."), List.of(), NOW);
        connect("101");
        inbox.addAll(List.of(original));
        drafts.save(draft);
        connect("102");
        assertThat(inbox.newest()).isEmpty();
        assertThat(drafts.find(draft.id())).isEmpty();
        assertThat(drafts.open()).isEmpty();
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> drafts.save(draft))
                .isInstanceOf(IllegalStateException.class);
        inbox.addAll(List.of(original));
        assertThat(inbox.waiting()).containsExactly(original);
        connect("101");
        assertThat(inbox.waiting()).isEmpty();
        assertThat(drafts.find(draft.id())).contains(draft);
    }

    private void connect(String account) {
        jdbi.useHandle(h ->
                h.execute("INSERT OR REPLACE INTO x_connection VALUES (1, ?, 'bot', 'token', 'token', 2, 1)", account));
    }

    @Test
    void reportsRunningStepsAndKeepsFailedAttempts() {
        var steps = new JdbiSteps(jdbi, Clock.systemUTC());
        inbox.addAll(List.of(mention("701", Optional.empty())));
        ScopedValue.where(zone.ancap.mechamises.application.knowledge.service.QueryContext.MENTION, "701")
                .run(() -> {
                    steps.run("screening", () -> {
                        assertThat(states()).containsExactly("running");
                        return true;
                    });
                    org.assertj.core.api.Assertions.assertThatThrownBy(() -> steps.run("wiki", () -> {
                                throw new IllegalStateException();
                            }))
                            .isInstanceOf(IllegalStateException.class);
                });
        assertThat(states()).containsExactly("done", "failed");
    }

    private List<String> states() {
        return jdbi.withHandle(h -> h.createQuery("SELECT status FROM active_processing_step ORDER BY id")
                .mapTo(String.class)
                .list());
    }

    private static Mention mention(String id, Optional<ParentPost> parent) {
        return new Mention(new PostId(id), AUTHOR, new PostText("Größe?"), Language.GERMAN, parent, true);
    }
}
