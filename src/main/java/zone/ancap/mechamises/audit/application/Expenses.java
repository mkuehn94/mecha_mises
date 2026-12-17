package zone.ancap.mechamises.audit.application;

import java.math.BigDecimal;
import java.time.Instant;
import zone.ancap.mechamises.audit.domain.Expense;
import zone.ancap.mechamises.audit.domain.Provider;

/** Port: keeps the books on what the bot spends. */
public interface Expenses {

    void record(Expense expense);

    /** Returns how many US dollars went to the provider since the given moment, that moment included. */
    BigDecimal spentSince(Instant start, Provider provider);
}
