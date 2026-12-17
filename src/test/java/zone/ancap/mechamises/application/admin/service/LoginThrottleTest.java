package zone.ancap.mechamises.application.admin.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

class LoginThrottleTest {

    private static final String CLIENT = "203.0.113.7";

    private final TestClock clock = new TestClock();
    private final LoginThrottle throttle = new LoginThrottle(clock);

    @Test
    void allowsAFewTriesWithoutWaiting() {
        assertThat(triesAdmitted(5)).isEqualTo(3);
    }

    @Test
    void doublesTheWaitAfterEachFurtherTry() {
        triesAdmitted(3);

        assertAdmittedAfter(Duration.ofSeconds(5));
        assertAdmittedAfter(Duration.ofSeconds(10));
        assertAdmittedAfter(Duration.ofSeconds(20));
    }

    @Test
    void neverMakesAnyoneWaitLongerThanAQuarterOfAnHour() {
        for (int i = 0; i < 50; i++) {
            clock.now = clock.now.plus(Duration.ofMinutes(15));
            assertThat(throttle.admit(CLIENT)).isTrue();
        }
    }

    @Test
    void doesNotCountTriesThatWereRefused() {
        triesAdmitted(20);

        assertAdmittedAfter(Duration.ofSeconds(5));
    }

    @Test
    void startsOverAfterASuccessfulLogin() {
        triesAdmitted(3);

        throttle.succeeded(CLIENT);

        assertThat(triesAdmitted(5)).isEqualTo(3);
    }

    @Test
    void treatsClientsSeparately() {
        triesAdmitted(5);

        assertThat(throttle.admit("203.0.113.8")).isTrue();
    }

    @Test
    void forgetsOldTries() {
        triesAdmitted(3);

        clock.now = clock.now.plus(Duration.ofHours(2));

        assertThat(triesAdmitted(5)).isEqualTo(3);
    }

    private int triesAdmitted(int tries) {
        int admitted = 0;
        for (int i = 0; i < tries; i++) {
            admitted += throttle.admit(CLIENT) ? 1 : 0;
        }
        return admitted;
    }

    private void assertAdmittedAfter(Duration wait) {
        clock.now = clock.now.plus(wait).minusMillis(1);
        assertThat(throttle.admit(CLIENT)).isFalse();
        clock.now = clock.now.plusMillis(1);
        assertThat(throttle.admit(CLIENT)).isTrue();
    }

    private static class TestClock extends Clock {

        private Instant now = Instant.parse("2026-12-17T10:00:00Z");

        @Override
        public Instant instant() {
            return now;
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            throw new UnsupportedOperationException();
        }
    }
}
