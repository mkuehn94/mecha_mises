package zone.ancap.mechamises.domain.policy;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import org.junit.jupiter.api.Test;

class PeriodTest {

    private static final Instant NOW = Instant.parse("2026-12-17T10:20:30Z");

    @Test
    void anHourRunsFromFullHourToFullHour() {
        assertThat(Period.HOUR.startOf(NOW)).isEqualTo("2026-12-17T10:00:00Z");
        assertThat(Period.HOUR.resetAfter(NOW)).isEqualTo("2026-12-17T11:00:00Z");
    }

    @Test
    void aDayRunsFromMidnightToMidnightInUtc() {
        assertThat(Period.DAY.startOf(NOW)).isEqualTo("2026-12-17T00:00:00Z");
        assertThat(Period.DAY.resetAfter(NOW)).isEqualTo("2026-12-18T00:00:00Z");
    }

    @Test
    void aNewPeriodBeginsExactlyAtTheReset() {
        Instant midnight = Instant.parse("2026-12-18T00:00:00Z");

        assertThat(Period.DAY.startOf(midnight)).isEqualTo(midnight);
        assertThat(Period.DAY.resetAfter(midnight)).isEqualTo("2026-12-19T00:00:00Z");
    }
}
