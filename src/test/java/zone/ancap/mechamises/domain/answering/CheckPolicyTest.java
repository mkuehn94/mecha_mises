package zone.ancap.mechamises.domain.answering;

import static org.assertj.core.api.Assertions.*;

import java.time.Instant;
import org.junit.jupiter.api.Test;

class CheckPolicyTest {
    @Test
    void respectsInitialDelayIntervalAndAttemptCap() {
        var policy = new CheckPolicy("a", 0, true, 60, 300, 5, 100);
        var start = Instant.EPOCH;
        assertThat(policy.due(start, 0, null, start.plusSeconds(59))).isFalse();
        assertThat(policy.due(start, 0, null, start.plusSeconds(60))).isTrue();
        var last = start.plusSeconds(60);
        assertThat(policy.due(start, 1, last, last.plusSeconds(299))).isFalse();
        assertThat(policy.due(start, 4, last, last.plusSeconds(300))).isTrue();
        assertThat(policy.due(start, 5, last, last.plusSeconds(301))).isFalse();
        assertThat(new CheckPolicy("a", 0, false, 0, 60, 10, 5).due(start, 0, null, last))
                .isFalse();
        assertThatThrownBy(() -> new CheckPolicy("a", 0, true, 0, 60, 1, 101))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
