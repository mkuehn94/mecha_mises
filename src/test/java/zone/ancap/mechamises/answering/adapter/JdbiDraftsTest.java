package zone.ancap.mechamises.answering.adapter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.jdbi.v3.core.JdbiException;
import org.junit.jupiter.api.Test;
import zone.ancap.mechamises.TestDatabase;
import zone.ancap.mechamises.answering.domain.Draft;
import zone.ancap.mechamises.answering.domain.DraftId;
import zone.ancap.mechamises.answering.domain.Operator;
import zone.ancap.mechamises.answering.domain.PostId;
import zone.ancap.mechamises.answering.domain.Reply;
import zone.ancap.mechamises.answering.domain.ReplyText;

class JdbiDraftsTest {

    private static final Instant WRITTEN_AT = Instant.parse("2026-12-17T10:00:00Z");
    private static final Instant LATER = WRITTEN_AT.plusSeconds(60);
    private static final Operator OPERATOR = new Operator("admin");
    private static final Draft PENDING = Draft.write(
            new DraftId(UUID.randomUUID()), new PostId("1001"), new ReplyText("Größe \"zählt\"."), WRITTEN_AT);

    private final JdbiDrafts drafts = new JdbiDrafts(TestDatabase.create());

    @Test
    void remembersADraftInEveryStatus() {
        Draft approved = PENDING.approve(OPERATOR, LATER);

        assertSurvivesStorage(PENDING);
        assertSurvivesStorage(approved);
        assertSurvivesStorage(approved.markPosted(new Reply(new PostId("2002"), LATER.plusSeconds(1))));
        assertSurvivesStorage(PENDING.deny(OPERATOR, LATER));
        assertSurvivesStorage(PENDING.expireIfOverdue(Duration.ZERO, LATER));
    }

    @Test
    void knowsWhichMentionsHaveADraft() {
        drafts.save(PENDING);

        assertThat(drafts.existsFor(new PostId("1001"))).isTrue();
        assertThat(drafts.existsFor(new PostId("1002"))).isFalse();
    }

    @Test
    void refusesASecondDraftForTheSameMention() {
        Draft secondForSameMention = Draft.write(
                new DraftId(UUID.randomUUID()), PENDING.mention(), new ReplyText("Another text."), WRITTEN_AT);
        drafts.save(PENDING);

        assertThatThrownBy(() -> drafts.save(secondForSameMention)).isInstanceOf(JdbiException.class);
        assertThat(drafts.find(PENDING.id())).contains(PENDING);
    }

    @Test
    void findsNothingUnderAnUnknownId() {
        assertThat(drafts.find(new DraftId(UUID.randomUUID()))).isEmpty();
    }

    private void assertSurvivesStorage(Draft draft) {
        drafts.save(draft);

        assertThat(drafts.find(draft.id())).contains(draft);
    }
}
