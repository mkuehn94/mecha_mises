package zone.ancap.mechamises.infrastructure.audit.adapter.out;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.EnumMap;
import java.util.Map;
import org.jdbi.v3.core.Jdbi;
import zone.ancap.mechamises.application.audit.port.out.Expenses;
import zone.ancap.mechamises.application.knowledge.service.QueryContext;
import zone.ancap.mechamises.domain.audit.Category;
import zone.ancap.mechamises.domain.audit.Expense;
import zone.ancap.mechamises.domain.audit.Provider;

/** Stores expenses in the database, in billionths of a dollar, because a short model call costs very little. */
public class JdbiExpenses implements Expenses {

    private static final int DECIMAL_PLACES = 9;

    private final Jdbi jdbi;

    public JdbiExpenses(Jdbi jdbi) {
        this.jdbi = jdbi;
    }

    @Override
    public void record(Expense expense) {
        String simulated =
                QueryContext.TEST.orElse(false) && QueryContext.MENTION.isBound() ? QueryContext.MENTION.get() : null;
        jdbi.useHandle(handle -> handle.createUpdate("""
            INSERT INTO expense (x_account_id, category, nano_usd, spent_at, test_mention_id, model, step_id, poll_id)
            VALUES (CASE WHEN :simulated IS NULL THEN (SELECT account_id FROM current_bot) ELSE 'testchat' END,
                    :category, :nanoUsd, :at, :simulated, :model, :step, :poll)
            """)
                .bind("simulated", simulated)
                .bind("poll", QueryContext.POLL.isBound() ? QueryContext.POLL.get() : null)
                .bind("step", QueryContext.STEP.isBound() ? QueryContext.STEP.get() : null)
                .bind("model", QueryContext.MODEL.isBound() ? QueryContext.MODEL.get() : null)
                .bind("category", expense.category().name())
                .bind("nanoUsd", toNanoUsd(expense.usd()))
                .bind("at", expense.at().toEpochMilli())
                .execute());
    }

    @Override
    public Map<Category, BigDecimal> spentByCategorySince(Instant start) {
        var spent = new EnumMap<Category, BigDecimal>(Category.class);
        for (Category category : Category.values()) {
            spent.put(category, BigDecimal.ZERO);
        }
        jdbi.useHandle(handle -> handle.createQuery(
                        "SELECT category, SUM(nano_usd) AS total FROM expense WHERE spent_at >= :start GROUP BY category")
                .bind("start", start.toEpochMilli())
                .map((row, context) -> Map.entry(
                        Category.valueOf(row.getString("category")),
                        BigDecimal.valueOf(row.getLong("total"), DECIMAL_PLACES)))
                .forEach(entry -> spent.put(entry.getKey(), entry.getValue())));
        return spent;
    }

    @Override
    public BigDecimal spentSince(Instant start, Provider provider) {
        return spentByCategorySince(start).entrySet().stream()
                .filter(entry -> entry.getKey().provider() == provider)
                .map(Map.Entry::getValue)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /** Rounds up, so that the books never show less than was spent. */
    private static long toNanoUsd(BigDecimal usd) {
        return usd.setScale(DECIMAL_PLACES, RoundingMode.UP).unscaledValue().longValueExact();
    }
}
