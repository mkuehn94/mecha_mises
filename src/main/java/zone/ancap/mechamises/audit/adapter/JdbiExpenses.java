package zone.ancap.mechamises.audit.adapter;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import org.jdbi.v3.core.Jdbi;
import zone.ancap.mechamises.audit.application.Expenses;
import zone.ancap.mechamises.audit.domain.Category;
import zone.ancap.mechamises.audit.domain.Expense;
import zone.ancap.mechamises.audit.domain.Provider;

/** Stores expenses in the database, in billionths of a dollar, because a short model call costs very little. */
public class JdbiExpenses implements Expenses {

    private static final int DECIMAL_PLACES = 9;

    private final Jdbi jdbi;

    public JdbiExpenses(Jdbi jdbi) {
        this.jdbi = jdbi;
    }

    @Override
    public void record(Expense expense) {
        jdbi.useHandle(handle -> handle.createUpdate(
                        "INSERT INTO expense (category, nano_usd, spent_at) VALUES (:category, :nanoUsd, :at)")
                .bind("category", expense.category().name())
                .bind("nanoUsd", toNanoUsd(expense.usd()))
                .bind("at", expense.at().toEpochMilli())
                .execute());
    }

    @Override
    public BigDecimal spentSince(Instant start, Provider provider) {
        long nanoUsd = jdbi.withHandle(handle -> handle.createQuery("""
                        SELECT COALESCE(SUM(nano_usd), 0) FROM expense
                        WHERE spent_at >= :start AND category IN (<categories>)
                        """)
                .bind("start", start.toEpochMilli())
                .bindList("categories", categoriesOf(provider))
                .mapTo(Long.class)
                .one());
        return BigDecimal.valueOf(nanoUsd, DECIMAL_PLACES);
    }

    private static List<String> categoriesOf(Provider provider) {
        return Arrays.stream(Category.values())
                .filter(category -> category.provider() == provider)
                .map(Category::name)
                .toList();
    }

    /** Rounds up, so that the books never show less than was spent. */
    private static long toNanoUsd(BigDecimal usd) {
        return usd.setScale(DECIMAL_PLACES, RoundingMode.UP).unscaledValue().longValueExact();
    }
}
