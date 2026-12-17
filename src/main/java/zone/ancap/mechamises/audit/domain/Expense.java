package zone.ancap.mechamises.audit.domain;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;

/** Money the bot spent on one call to an outside service. */
public record Expense(Category category, BigDecimal usd, Instant at) {

    public Expense {
        Objects.requireNonNull(category, "category");
        Objects.requireNonNull(usd, "usd");
        Objects.requireNonNull(at, "at");
    }
}
