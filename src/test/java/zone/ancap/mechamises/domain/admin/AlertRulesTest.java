package zone.ancap.mechamises.domain.admin;

import static org.assertj.core.api.Assertions.*;

import java.math.BigDecimal;
import java.util.Set;
import org.junit.jupiter.api.Test;

class AlertRulesTest {
    private final AlertRules rules = new AlertRules(80, 10, 5, Set.of(AlertRules.Route.BUDGET));

    @Test
    void distinguishesPrewarningFromExhaustedBudget() {
        assertThat(rules.budget("X_BUDGET", new BigDecimal("0.7999"), BigDecimal.ONE))
                .isEmpty();
        assertThat(rules.budget("X_BUDGET", new BigDecimal("0.80"), BigDecimal.ONE))
                .contains("X_BUDGET_WARN");
        assertThat(rules.budget("X_BUDGET", BigDecimal.ONE, BigDecimal.ONE)).contains("X_BUDGET_FULL");
        assertThat(rules.send("X_BUDGET_FULL")).isTrue();
        assertThat(rules.send("cases")).isFalse();
        assertThat(rules.send("retry")).isFalse();
        assertThat(rules.send("outage")).isFalse();
    }

    @Test
    void toleratesTwoPollingIntervalsAndTheConfiguredGracePeriod() {
        assertThat(rules.missingPoll(300000, 30)).isFalse();
        assertThat(rules.missingPoll(300001, 30)).isTrue();
        assertThat(rules.missingPoll(600000, 300)).isFalse();
        assertThat(rules.missingPoll(600001, 300)).isTrue();
        assertThatThrownBy(() -> new AlertRules(101, 10, 5, Set.of())).isInstanceOf(IllegalArgumentException.class);
    }
}
