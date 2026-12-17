package zone.ancap.mechamises.audit.adapter;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import zone.ancap.mechamises.TestDatabase;
import zone.ancap.mechamises.audit.domain.Category;
import zone.ancap.mechamises.audit.domain.Expense;
import zone.ancap.mechamises.audit.domain.Provider;

class JdbiExpensesTest {

    private static final Instant MIDNIGHT = Instant.parse("2026-12-17T00:00:00Z");

    private final JdbiExpenses expenses = new JdbiExpenses(TestDatabase.create());

    @Test
    void hasSpentNothingAtFirst() {
        assertThat(expenses.spentSince(MIDNIGHT, Provider.X)).isEqualByComparingTo("0");
    }

    @Test
    void addsUpTinyAmountsWithoutRoundingThemAway() {
        for (int i = 0; i < 10; i++) {
            spend(Category.SEARCH_TERMS, "0.0000123", MIDNIGHT);
        }

        assertThat(expenses.spentSince(MIDNIGHT, Provider.INFERENCE)).isEqualByComparingTo("0.000123");
    }

    @Test
    void countsOnlyTheProviderAndTheTimeAskedFor() {
        spend(Category.X_MENTIONS, "0.001", MIDNIGHT);
        spend(Category.X_PARENT_POSTS, "0.005", MIDNIGHT.plusSeconds(1));
        spend(Category.X_MENTIONS, "1", MIDNIGHT.minusMillis(1));
        spend(Category.REPLY, "1", MIDNIGHT);

        assertThat(expenses.spentSince(MIDNIGHT, Provider.X)).isEqualByComparingTo("0.006");
    }

    private void spend(Category category, String usd, Instant at) {
        expenses.record(new Expense(category, new BigDecimal(usd), at));
    }
}
