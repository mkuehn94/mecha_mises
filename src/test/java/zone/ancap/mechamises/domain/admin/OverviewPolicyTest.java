package zone.ancap.mechamises.domain.admin;

import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class OverviewPolicyTest {
    @Test
    void acceptsBothEndsOfEachRange() {
        new OverviewPolicy("", 0, 2, 1, 0);
        new OverviewPolicy("account", 1, 300, 200, 3650);
    }

    @Test
    void requiresAnAccountAndNonNegativeVersion() {
        assertThatIllegalArgumentException().isThrownBy(() -> new OverviewPolicy(null, 0, 10, 50, 0));
        assertThatIllegalArgumentException().isThrownBy(() -> new OverviewPolicy("", -1, 10, 50, 0));
    }

    @ParameterizedTest
    @CsvSource({"1,50,0", "301,50,0", "10,0,0", "10,201,0", "10,50,-1", "10,50,3651"})
    void rejectsUnsupportedSettings(int seconds, int size, int days) {
        assertThatIllegalArgumentException().isThrownBy(() -> new OverviewPolicy("a", 0, seconds, size, days));
    }
}
