package zone.ancap.mechamises.infrastructure.audit.adapter.out;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;
import org.junit.jupiter.api.Test;
import zone.ancap.mechamises.domain.audit.Category;
import zone.ancap.mechamises.domain.audit.Expense;
import zone.ancap.mechamises.domain.audit.Provider;
import zone.ancap.mechamises.infrastructure.config.TestDatabase;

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

    @Test
    void showsWhatEachCategoryCost() {
        spend(Category.REPLY, "0.1", MIDNIGHT);
        spend(Category.REPLY, "0.2", MIDNIGHT);
        spend(Category.X_REPLIES, "0.01", MIDNIGHT);
        spend(Category.X_MENTIONS, "1", MIDNIGHT.minusMillis(1));

        Map<Category, BigDecimal> spent = expenses.spentByCategorySince(MIDNIGHT);

        assertThat(spent).containsOnlyKeys(Category.values());
        assertThat(spent.get(Category.REPLY)).isEqualByComparingTo("0.3");
        assertThat(spent.get(Category.X_REPLIES)).isEqualByComparingTo("0.01");
        assertThat(spent.get(Category.X_MENTIONS)).isEqualByComparingTo("0");
    }

    private void spend(Category category, String usd, Instant at) {
        expenses.record(new Expense(category, new BigDecimal(usd), at));
    }
}
