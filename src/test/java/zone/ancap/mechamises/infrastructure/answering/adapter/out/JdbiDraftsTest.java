package zone.ancap.mechamises.infrastructure.answering.adapter.out;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.jdbi.v3.core.JdbiException;
import org.junit.jupiter.api.Test;
import zone.ancap.mechamises.domain.answering.Draft;
import zone.ancap.mechamises.domain.answering.DraftId;
import zone.ancap.mechamises.domain.answering.Operator;
import zone.ancap.mechamises.domain.answering.PostId;
import zone.ancap.mechamises.domain.answering.Reply;
import zone.ancap.mechamises.domain.answering.ReplyText;
import zone.ancap.mechamises.domain.answering.Source;
import zone.ancap.mechamises.infrastructure.config.TestDatabase;

class JdbiDraftsTest {

    private static final Instant WRITTEN_AT = Instant.parse("2026-12-17T10:00:00Z");
    private static final Instant LATER = WRITTEN_AT.plusSeconds(60);
    private static final Operator OPERATOR = new Operator("admin");
    private static final List<Source> SOURCES =
            List.of(new Source("Steuer als Raub", "Erste Stelle."), new Source("Inflation", "Zweite Stelle."));
    private static final Draft PENDING = Draft.write(
            new DraftId(UUID.randomUUID()), new PostId("1001"), new ReplyText("Größe \"zählt\"."), SOURCES, WRITTEN_AT);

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
    void storesTheHistoryAndRejectsAnOlderApproval() {
        drafts.save(PENDING);
        Draft first = PENDING.edit(new ReplyText("First edit"), OPERATOR, LATER);
        assertSurvivesStorage(first);
        Draft second = first.edit(new ReplyText("Second edit"), OPERATOR, LATER.plusSeconds(5));
        assertSurvivesStorage(second);
        assertThatThrownBy(() -> drafts.save(first.approve(OPERATOR, LATER))).isInstanceOf(IllegalStateException.class);
        assertSurvivesStorage(second.approve(OPERATOR, LATER.plusSeconds(10)));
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
                new DraftId(UUID.randomUUID()),
                PENDING.mention(),
                new ReplyText("Another text."),
                List.of(),
                WRITTEN_AT);
        drafts.save(PENDING);

        assertThatThrownBy(() -> drafts.save(secondForSameMention)).isInstanceOf(JdbiException.class);
        assertThat(drafts.find(PENDING.id())).contains(PENDING);
    }

    @Test
    void listsDraftsThatStillNeedTheOperatorOldestFirst() {
        Draft older = draft("1", WRITTEN_AT.minusSeconds(60));
        Draft approved = draft("2", WRITTEN_AT).approve(OPERATOR, LATER);
        Draft newer = draft("3", LATER);
        drafts.save(newer);
        drafts.save(approved);
        drafts.save(older);
        drafts.save(draft("4", WRITTEN_AT).deny(OPERATOR, LATER));

        assertThat(drafts.open()).containsExactly(older, approved, newer);
    }

    @Test
    void listsFinishedDraftsNewestDecisionFirst() {
        Draft denied = draft("1", WRITTEN_AT).deny(OPERATOR, LATER);
        Draft expired = draft("2", WRITTEN_AT).expireIfOverdue(Duration.ZERO, LATER.plusSeconds(20));
        Draft posted = draft("3", WRITTEN_AT)
                .approve(OPERATOR, LATER)
                .markPosted(new Reply(new PostId("2002"), LATER.plusSeconds(10)));
        drafts.save(PENDING);
        drafts.save(denied);
        drafts.save(expired);
        drafts.save(posted);

        assertThat(drafts.finished(10)).containsExactly(expired, posted, denied);
        assertThat(drafts.finished(1)).containsExactly(expired);
    }

    @Test
    void findsNothingUnderAnUnknownId() {
        assertThat(drafts.find(new DraftId(UUID.randomUUID()))).isEmpty();
    }

    private static Draft draft(String mention, Instant writtenAt) {
        return Draft.write(
                new DraftId(UUID.randomUUID()), new PostId(mention), new ReplyText("Yes."), List.of(), writtenAt);
    }

    private void assertSurvivesStorage(Draft draft) {
        drafts.save(draft);

        assertThat(drafts.find(draft.id())).contains(draft);
    }
}
