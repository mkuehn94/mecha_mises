package zone.ancap.mechamises.application.answering.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import org.junit.jupiter.api.Test;

class PollingPaceTest {

    private final PollingPace pace = new PollingPace(Duration.ofMinutes(1), Duration.ofMinutes(5));

    @Test
    void keepsTheIntervalWhileAllIsWell() {
        pace.succeeded();

        assertThat(pace.pause()).isEqualTo(Duration.ofMinutes(1));
    }

    @Test
    void pausesLongerAfterEachFailureUpToAMaximum() {
        pace.failed();
        assertThat(pace.pause()).isEqualTo(Duration.ofMinutes(2));
        pace.failed();
        assertThat(pace.pause()).isEqualTo(Duration.ofMinutes(4));
        pace.failed();
        assertThat(pace.pause()).isEqualTo(Duration.ofMinutes(5));
    }

    @Test
    void returnsToTheIntervalAfterASuccess() {
        pace.failed();
        pace.failed();

        pace.succeeded();

        assertThat(pace.pause()).isEqualTo(Duration.ofMinutes(1));
    }
}
