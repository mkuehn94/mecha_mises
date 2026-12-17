package zone.ancap.mechamises.infrastructure.answering.adapter.out;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;
import org.jdbi.v3.core.Handle;
import org.jdbi.v3.core.Jdbi;
import zone.ancap.mechamises.application.answering.port.in.Gauge;
import zone.ancap.mechamises.application.answering.port.in.LimitReport;
import zone.ancap.mechamises.application.answering.port.out.DraftAllowance;
import zone.ancap.mechamises.application.answering.port.out.ReadingAllowance;
import zone.ancap.mechamises.application.audit.port.out.Expenses;
import zone.ancap.mechamises.domain.answering.AuthorId;
import zone.ancap.mechamises.domain.answering.IgnoreReason;
import zone.ancap.mechamises.domain.audit.Provider;
import zone.ancap.mechamises.domain.policy.Limit;
import zone.ancap.mechamises.domain.policy.Limits;
import zone.ancap.mechamises.domain.policy.Period;
import zone.ancap.mechamises.domain.policy.Usage;
import zone.ancap.mechamises.domain.policy.Usd;

/** Holds what the bot has done and spent so far against the operator's limits. */
public class LimitCheck implements DraftAllowance, ReadingAllowance, LimitReport {

    private static final List<String> REASONS_THAT_COST_MONEY = Arrays.stream(IgnoreReason.values())
            .filter(IgnoreReason::costsMoney)
            .map(IgnoreReason::name)
            .toList();

    private final Supplier<Limits> limits;
    private final Jdbi jdbi;
    private final Expenses expenses;
    private final Clock clock;

    /** Takes a supplier, because the operator can change the limits at any time. */
    public LimitCheck(Supplier<Limits> limits, Jdbi jdbi, Expenses expenses, Clock clock) {
        this.limits = limits;
        this.jdbi = jdbi;
        this.expenses = expenses;
        this.clock = clock;
    }

    @Override
    public Optional<String> limitReachedFor(AuthorId author) {
        Instant now = clock.instant();
        return limits.get().reachedBy(usageBy(author, now), now).map(Limit::name);
    }

    @Override
    public boolean mayRead() {
        return !spentToday(Provider.X, clock.instant()).isAtLeast(limits.get().dailyXBudget());
    }

    @Override
    public List<Gauge> gauges() {
        Instant now = clock.instant();
        Instant today = Period.DAY.startOf(now);
        Limits current = limits.get();
        Optional<Instant> nextHour = Optional.of(Period.HOUR.resetAfter(now));
        Optional<Instant> tomorrow = Optional.of(Period.DAY.resetAfter(now));
        return jdbi.withHandle(handle -> List.of(
                gauge(
                        Limit.DRAFTS_PER_HOUR,
                        draftsSince(handle, Period.HOUR.startOf(now)),
                        current.draftsPerHour(),
                        nextHour),
                gauge(Limit.DRAFTS_PER_DAY, draftsSince(handle, today), current.draftsPerDay(), tomorrow),
                gauge(Limit.PENDING_DRAFTS, pendingDrafts(handle), current.pendingDrafts(), Optional.empty()),
                gauge(
                        Limit.INFERENCE_BUDGET,
                        spentToday(Provider.INFERENCE, now),
                        current.dailyInferenceBudget(),
                        tomorrow),
                gauge(Limit.X_BUDGET, spentToday(Provider.X, now), current.dailyXBudget(), tomorrow)));
    }

    private static Gauge gauge(Limit limit, int used, int allowed, Optional<Instant> resetsAt) {
        return new Gauge(limit.name(), BigDecimal.valueOf(used), BigDecimal.valueOf(allowed), resetsAt);
    }

    private static Gauge gauge(Limit limit, Usd used, Usd allowed, Optional<Instant> resetsAt) {
        return new Gauge(limit.name(), used.amount(), allowed.amount(), resetsAt);
    }

    private Usage usageBy(AuthorId author, Instant now) {
        Instant today = Period.DAY.startOf(now);
        return jdbi.withHandle(handle -> new Usage(
                draftsSince(handle, Period.HOUR.startOf(now)),
                draftsSince(handle, today),
                paidMentionsSince(handle, today, author),
                lastDraftFor(handle, author),
                pendingDrafts(handle),
                spentToday(Provider.INFERENCE, now),
                spentToday(Provider.X, now)));
    }

    private Usd spentToday(Provider provider, Instant now) {
        return new Usd(expenses.spentSince(Period.DAY.startOf(now), provider));
    }

    private static int draftsSince(Handle handle, Instant start) {
        return handle.createQuery("SELECT COUNT(*) FROM active_draft WHERE written_at >= :start")
                .bind("start", start.toEpochMilli())
                .mapTo(Integer.class)
                .one();
    }

    private static int paidMentionsSince(Handle handle, Instant start, AuthorId author) {
        return handle.createQuery("""
                        SELECT (SELECT COUNT(*) FROM active_draft draft JOIN active_mention mention ON mention.id = draft.mention_id
                                WHERE mention.author_id = :author AND draft.written_at >= :start)
                             + (SELECT COUNT(*) FROM active_ignored_mention
                                WHERE author_id = :author AND ignored_at >= :start AND reason IN (<reasons>))
                        """)
                .bind("author", author.value())
                .bind("start", start.toEpochMilli())
                .bindList("reasons", REASONS_THAT_COST_MONEY)
                .mapTo(Integer.class)
                .one();
    }

    private static Optional<Instant> lastDraftFor(Handle handle, AuthorId author) {
        return handle.createQuery("""
                        SELECT draft.written_at FROM active_draft draft JOIN active_mention mention ON mention.id = draft.mention_id
                        WHERE mention.author_id = :author ORDER BY draft.written_at DESC LIMIT 1
                        """)
                .bind("author", author.value())
                .mapTo(Long.class)
                .findOne()
                .map(Instant::ofEpochMilli);
    }

    private static int pendingDrafts(Handle handle) {
        return handle.createQuery("SELECT COUNT(*) FROM active_draft WHERE status = 'pending'")
                .mapTo(Integer.class)
                .one();
    }
}
