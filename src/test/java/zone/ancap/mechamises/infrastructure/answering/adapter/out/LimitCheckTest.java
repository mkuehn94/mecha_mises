package zone.ancap.mechamises.infrastructure.answering.adapter.out;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.jdbi.v3.core.Jdbi;
import org.junit.jupiter.api.Test;
import zone.ancap.mechamises.application.answering.port.in.Gauge;
import zone.ancap.mechamises.domain.answering.AuthorId;
import zone.ancap.mechamises.domain.answering.Draft;
import zone.ancap.mechamises.domain.answering.DraftId;
import zone.ancap.mechamises.domain.answering.IgnoreReason;
import zone.ancap.mechamises.domain.answering.IgnoredMention;
import zone.ancap.mechamises.domain.answering.Language;
import zone.ancap.mechamises.domain.answering.Mention;
import zone.ancap.mechamises.domain.answering.Operator;
import zone.ancap.mechamises.domain.answering.PostId;
import zone.ancap.mechamises.domain.answering.PostText;
import zone.ancap.mechamises.domain.answering.ReplyText;
import zone.ancap.mechamises.domain.audit.Category;
import zone.ancap.mechamises.domain.audit.Expense;
import zone.ancap.mechamises.domain.policy.Limits;
import zone.ancap.mechamises.domain.policy.Usd;
import zone.ancap.mechamises.infrastructure.audit.adapter.out.JdbiExpenses;
import zone.ancap.mechamises.infrastructure.config.TestDatabase;

class LimitCheckTest {

    private static final Instant NOW = Instant.parse("2026-12-17T10:30:00Z");
    private static final Instant EARLIER_TODAY = Instant.parse("2026-12-17T08:00:00Z");
    private static final Instant YESTERDAY = Instant.parse("2026-12-16T23:59:00Z");
    private static final AuthorId ALICE = new AuthorId("1");
    private static final AuthorId BOB = new AuthorId("2");
    private static final Limits LIMITS = new Limits(2, 4, 3, Duration.ofMinutes(2), 3, Usd.of("1"), Usd.of("1"));

    private final Jdbi jdbi = TestDatabase.create();
    private final JdbiDrafts drafts = new JdbiDrafts(jdbi);
    private final JdbiExpenses expenses = new JdbiExpenses(jdbi);
    private final LimitCheck check = new LimitCheck(() -> LIMITS, jdbi, expenses, Clock.fixed(NOW, ZoneOffset.UTC));

    private int nextId = 1;

    @Test
    void allowsADraftWhenNothingWasUsed() {
        assertThat(check.limitReachedFor(ALICE)).isEmpty();
        assertThat(check.mayRead()).isTrue();
    }

    @Test
    void countsTheDraftsOfThisHour() {
        denied(draft(BOB, Instant.parse("2026-12-17T09:59:00Z")));
        denied(draft(BOB, Instant.parse("2026-12-17T10:00:00Z")));
        assertThat(check.limitReachedFor(ALICE)).isEmpty();

        denied(draft(BOB, Instant.parse("2026-12-17T10:01:00Z")));
        assertThat(check.limitReachedFor(ALICE)).contains("DRAFTS_PER_HOUR");
    }

    @Test
    void countsTheDraftsOfToday() {
        for (int i = 0; i < 3; i++) {
            denied(draft(BOB, EARLIER_TODAY));
        }
        denied(draft(BOB, YESTERDAY));
        assertThat(check.limitReachedFor(ALICE)).isEmpty();

        denied(draft(BOB, EARLIER_TODAY));
        assertThat(check.limitReachedFor(ALICE)).contains("DRAFTS_PER_DAY");
    }

    @Test
    void countsWhatAnAuthorCostTodayWithOrWithoutADraft() {
        denied(draft(ALICE, EARLIER_TODAY));
        ignored(ALICE, IgnoreReason.NOT_SERIOUS, EARLIER_TODAY);
        ignored(ALICE, IgnoreReason.NOT_SERIOUS, YESTERDAY);
        ignored(ALICE, IgnoreReason.NOTHING_ASKED, EARLIER_TODAY);
        ignored(ALICE, IgnoreReason.LIMIT_REACHED, EARLIER_TODAY);
        assertThat(check.limitReachedFor(ALICE)).isEmpty();

        ignored(ALICE, IgnoreReason.NO_SOURCE_FOUND, EARLIER_TODAY);
        assertThat(check.limitReachedFor(ALICE)).contains("PAID_MENTIONS_PER_AUTHOR_PER_DAY");
        assertThat(check.limitReachedFor(BOB)).isEmpty();
    }

    @Test
    void makesOnlyTheSameAuthorWait() {
        denied(draft(ALICE, NOW.minusSeconds(60)));

        assertThat(check.limitReachedFor(ALICE)).contains("AUTHOR_COOLDOWN");
        assertThat(check.limitReachedFor(BOB)).isEmpty();
    }

    @Test
    void countsOnlyDraftsThatStillAwaitReview() {
        draft(BOB, YESTERDAY);
        draft(BOB, YESTERDAY);
        denied(draft(BOB, YESTERDAY));
        assertThat(check.limitReachedFor(ALICE)).isEmpty();

        draft(BOB, YESTERDAY);
        assertThat(check.limitReachedFor(ALICE)).contains("PENDING_DRAFTS");
    }

    @Test
    void keepsTheBudgetsForModelsAndXApart() {
        spend(Category.REPLY, "5", YESTERDAY);
        spend(Category.REPLY, "0.6", EARLIER_TODAY);
        spend(Category.X_MENTIONS, "0.6", EARLIER_TODAY);
        assertThat(check.limitReachedFor(ALICE)).isEmpty();

        spend(Category.CLASSIFICATION, "0.4", EARLIER_TODAY);
        assertThat(check.limitReachedFor(ALICE)).contains("INFERENCE_BUDGET");
        assertThat(check.mayRead()).isTrue();

        spend(Category.X_PARENT_POSTS, "0.4", EARLIER_TODAY);
        assertThat(check.mayRead()).isFalse();
    }

    @Test
    void reportsHowMuchOfEachLimitIsUsedAndWhenItStartsAgain() {
        draft(BOB, EARLIER_TODAY);
        draft(BOB, NOW);
        spend(Category.REPLY, "0.25", EARLIER_TODAY);
        Instant nextHour = Instant.parse("2026-12-17T11:00:00Z");
        Instant midnight = Instant.parse("2026-12-18T00:00:00Z");

        assertThat(check.gauges())
                .containsExactly(
                        new Gauge("DRAFTS_PER_HOUR", new BigDecimal("1"), new BigDecimal("2"), Optional.of(nextHour)),
                        new Gauge("DRAFTS_PER_DAY", new BigDecimal("2"), new BigDecimal("4"), Optional.of(midnight)),
                        new Gauge("PENDING_DRAFTS", new BigDecimal("2"), new BigDecimal("3"), Optional.empty()),
                        new Gauge(
                                "INFERENCE_BUDGET", new BigDecimal("0.25"), new BigDecimal("1"), Optional.of(midnight)),
                        new Gauge("X_BUDGET", new BigDecimal("0"), new BigDecimal("1"), Optional.of(midnight)));
    }

    private Draft draft(AuthorId author, Instant at) {
        PostId mention = receive(author);
        Draft draft = Draft.write(new DraftId(UUID.randomUUID()), mention, new ReplyText("Yes."), List.of(), at);
        drafts.save(draft);
        return draft;
    }

    private void denied(Draft draft) {
        drafts.save(draft.deny(new Operator("admin"), NOW));
    }

    private void ignored(AuthorId author, IgnoreReason reason, Instant at) {
        new JdbiIgnoredMentions(jdbi).save(new IgnoredMention(receive(author), author, reason, "x", at));
    }

    private PostId receive(AuthorId author) {
        PostId id = new PostId(String.valueOf(nextId++));
        new JdbiInbox(jdbi, Clock.systemUTC())
                .addAll(List.of(new Mention(id, author, new PostText("?"), Language.ENGLISH, Optional.empty(), true)));
        return id;
    }

    private void spend(Category category, String usd, Instant at) {
        expenses.record(new Expense(category, new BigDecimal(usd), at));
    }
}
