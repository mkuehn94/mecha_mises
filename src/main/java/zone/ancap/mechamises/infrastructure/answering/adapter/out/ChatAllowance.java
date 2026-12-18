package zone.ancap.mechamises.infrastructure.answering.adapter.out;

import java.time.Instant;
import java.util.Optional;
import zone.ancap.mechamises.application.answering.port.out.DraftAllowance;
import zone.ancap.mechamises.application.audit.port.out.Expenses;
import zone.ancap.mechamises.domain.answering.AuthorId;
import zone.ancap.mechamises.domain.audit.Provider;
import zone.ancap.mechamises.domain.policy.Limit;
import zone.ancap.mechamises.domain.policy.Period;
import zone.ancap.mechamises.domain.policy.Usd;

/**
 * Test chats share only the daily model budget with X. The other limits protect the review queue and stop strangers from
 * using up the budget, so they would only interrupt an operator's conversation.
 */
public record ChatAllowance(Expenses expenses, Usd dailyInferenceBudget) implements DraftAllowance {
    @Override
    public Optional<String> limitReachedFor(AuthorId author) {
        var spentToday = new Usd(expenses.spentSince(Period.DAY.startOf(Instant.now()), Provider.INFERENCE));
        return spentToday.isAtLeast(dailyInferenceBudget)
                ? Optional.of(Limit.INFERENCE_BUDGET.name())
                : Optional.empty();
    }
}
