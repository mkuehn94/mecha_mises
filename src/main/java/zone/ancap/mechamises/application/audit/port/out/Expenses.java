package zone.ancap.mechamises.application.audit.port.out;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;
import zone.ancap.mechamises.domain.audit.Category;
import zone.ancap.mechamises.domain.audit.Expense;
import zone.ancap.mechamises.domain.audit.Provider;

/** Port: keeps the books on what the bot spends. */
public interface Expenses {

    void record(Expense expense);

    /** Returns how many US dollars were spent on each category since the given moment, including those with none. */
    Map<Category, BigDecimal> spentByCategorySince(Instant start);

    /** Returns how many US dollars went to the provider since the given moment, that moment included. */
    BigDecimal spentSince(Instant start, Provider provider);
}
