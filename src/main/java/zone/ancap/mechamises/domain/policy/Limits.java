package zone.ancap.mechamises.domain.policy;

import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.Objects;
import java.util.Optional;

/**
 * The limits the operator sets to keep costs and the review queue under control.
 *
 * <p>They are checked before a draft is written. A budget can therefore be overshot by the cost of the last draft.
 */
public record Limits(
        int draftsPerHour,
        int draftsPerDay,
        int paidMentionsPerAuthorPerDay,
        Duration authorCooldown,
        int pendingDrafts,
        Usd dailyInferenceBudget,
        Usd dailyXBudget) {

    public Limits {
        requireNotNegative(draftsPerHour, "draftsPerHour");
        requireNotNegative(draftsPerDay, "draftsPerDay");
        requireNotNegative(paidMentionsPerAuthorPerDay, "paidMentionsPerAuthorPerDay");
        requireNotNegative(authorCooldown.toMillis(), "authorCooldown");
        requireNotNegative(pendingDrafts, "pendingDrafts");
        Objects.requireNonNull(dailyInferenceBudget, "dailyInferenceBudget");
        Objects.requireNonNull(dailyXBudget, "dailyXBudget");
    }

    /** Returns the first limit that forbids another draft, or nothing if one may be written. */
    public Optional<Limit> reachedBy(Usage usage, Instant now) {
        return Arrays.stream(Limit.values())
                .filter(limit -> isReached(limit, usage, now))
                .findFirst();
    }

    private boolean isReached(Limit limit, Usage usage, Instant now) {
        return switch (limit) {
            case DRAFTS_PER_HOUR -> usage.draftsThisHour() >= draftsPerHour;
            case DRAFTS_PER_DAY -> usage.draftsToday() >= draftsPerDay;
            case PAID_MENTIONS_PER_AUTHOR_PER_DAY -> usage.paidMentionsByAuthorToday() >= paidMentionsPerAuthorPerDay;
            case AUTHOR_COOLDOWN -> isCoolingDown(usage, now);
            case PENDING_DRAFTS -> usage.pendingDrafts() >= pendingDrafts;
            case INFERENCE_BUDGET -> usage.inferenceSpentToday().isAtLeast(dailyInferenceBudget);
            case X_BUDGET -> usage.xSpentToday().isAtLeast(dailyXBudget);
        };
    }

    private boolean isCoolingDown(Usage usage, Instant now) {
        return usage.lastDraftForAuthor()
                .map(lastDraft -> now.isBefore(lastDraft.plus(authorCooldown)))
                .orElse(false);
    }

    private static void requireNotNegative(long value, String name) {
        if (value < 0) {
            throw new IllegalArgumentException(name + " cannot be negative: " + value);
        }
    }
}
