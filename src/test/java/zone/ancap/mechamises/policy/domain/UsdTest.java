package zone.ancap.mechamises.policy.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class UsdTest {

    @Test
    void comparesAmounts() {
        assertThat(Usd.of("1.00").isAtLeast(Usd.of("0.999"))).isTrue();
        assertThat(Usd.of("1.00").isAtLeast(Usd.of("1"))).isTrue();
        assertThat(Usd.of("0.999").isAtLeast(Usd.of("1.00"))).isFalse();
    }

    @Test
    void treatsTheSameAmountAsEqualHoweverItIsWritten() {
        assertThat(Usd.of("1.00")).isEqualTo(Usd.of("1"));
    }

    @Test
    void rejectsNegativeAmounts() {
        assertThatThrownBy(() -> Usd.of("-0.01")).isInstanceOf(IllegalArgumentException.class);
    }
}
