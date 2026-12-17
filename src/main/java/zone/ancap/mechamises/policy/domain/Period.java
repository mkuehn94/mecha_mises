package zone.ancap.mechamises.policy.domain;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

/**
 * A stretch of time over which usage is counted before the counter starts again at zero.
 *
 * <p>Periods follow the clock in UTC, so every counter of the same period resets at the same, predictable moment.
 */
public enum Period {
    HOUR(ChronoUnit.HOURS),
    DAY(ChronoUnit.DAYS);

    private final ChronoUnit unit;

    Period(ChronoUnit unit) {
        this.unit = unit;
    }

    public Instant startOf(Instant moment) {
        return moment.truncatedTo(unit);
    }

    public Instant resetAfter(Instant moment) {
        return startOf(moment).plus(1, unit);
    }
}
