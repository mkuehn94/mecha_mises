package zone.ancap.mechamises.policy.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class LimitsTest {

    private static final Instant NOW = Instant.parse("2026-12-17T10:20:30Z");
    private static final Duration COOLDOWN = Duration.ofMinutes(10);
    private static final Limits LIMITS = new Limits(5, 20, 3, COOLDOWN, 10, Usd.of("2.00"), Usd.of("1.00"));

    private static final Optional<Instant> NEVER = Optional.empty();
    private static final Usd NOTHING = Usd.of("0");

    @Test
    void allowsADraftWhileEveryLimitHasRoom() {
        Usage justBelow = new Usage(4, 19, 2, Optional.of(NOW.minus(COOLDOWN)), 9, Usd.of("1.99"), Usd.of("0.99"));

        assertThat(LIMITS.reachedBy(justBelow, NOW)).isEmpty();
    }

    @Test
    void stopsAtTheHourlyNumberOfDrafts() {
        assertThat(LIMITS.reachedBy(new Usage(5, 5, 0, NEVER, 0, NOTHING, NOTHING), NOW))
                .contains(Limit.DRAFTS_PER_HOUR);
    }

    @Test
    void stopsAtTheDailyNumberOfDrafts() {
        assertThat(LIMITS.reachedBy(new Usage(0, 20, 0, NEVER, 0, NOTHING, NOTHING), NOW))
                .contains(Limit.DRAFTS_PER_DAY);
    }

    @Test
    void stopsAtTheDailyNumberOfPaidMentionsByOneAuthor() {
        assertThat(LIMITS.reachedBy(new Usage(0, 3, 3, NEVER, 0, NOTHING, NOTHING), NOW))
                .contains(Limit.PAID_MENTIONS_PER_AUTHOR_PER_DAY);
    }

    @Test
    void makesAnAuthorWaitBetweenDrafts() {
        Optional<Instant> tooRecent = Optional.of(NOW.minus(COOLDOWN).plusSeconds(1));

        assertThat(LIMITS.reachedBy(new Usage(0, 1, 1, tooRecent, 0, NOTHING, NOTHING), NOW))
                .contains(Limit.AUTHOR_COOLDOWN);
    }

    @Test
    void stopsWhenTooManyDraftsAwaitReview() {
        assertThat(LIMITS.reachedBy(new Usage(0, 0, 0, NEVER, 10, NOTHING, NOTHING), NOW))
                .contains(Limit.PENDING_DRAFTS);
    }

    @Test
    void stopsWhenTheInferenceBudgetIsSpent() {
        assertThat(LIMITS.reachedBy(new Usage(0, 0, 0, NEVER, 0, Usd.of("2.00"), NOTHING), NOW))
                .contains(Limit.INFERENCE_BUDGET);
    }

    @Test
    void stopsWhenTheXBudgetIsSpent() {
        assertThat(LIMITS.reachedBy(new Usage(0, 0, 0, NEVER, 0, NOTHING, Usd.of("1.00")), NOW))
                .contains(Limit.X_BUDGET);
    }

    @Test
    void aLimitOfZeroStopsEveryDraft() {
        Limits paused = new Limits(0, 20, 3, COOLDOWN, 10, Usd.of("2.00"), Usd.of("1.00"));

        assertThat(paused.reachedBy(new Usage(0, 0, 0, NEVER, 0, NOTHING, NOTHING), NOW))
                .contains(Limit.DRAFTS_PER_HOUR);
    }

    @Test
    void rejectsNegativeLimits() {
        assertThatThrownBy(() -> new Limits(-1, 20, 3, COOLDOWN, 10, NOTHING, NOTHING))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Limits(5, 20, 3, Duration.ofSeconds(-1), 10, NOTHING, NOTHING))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
