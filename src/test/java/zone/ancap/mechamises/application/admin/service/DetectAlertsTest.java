package zone.ancap.mechamises.application.admin.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.*;
import org.junit.jupiter.api.Test;
import zone.ancap.mechamises.application.admin.port.in.Activity.*;
import zone.ancap.mechamises.application.answering.port.in.Gauge;
import zone.ancap.mechamises.domain.admin.AlertRules;
import zone.ancap.mechamises.domain.answering.RunPolicy;

class DetectAlertsTest {
    private final DetectAlerts monitor = new DetectAlerts(new AlertRules(80, 10, 5, Set.of()));
    private final RunPolicy active = mode("1", true, false);
    private final Snapshot empty = new Snapshot(List.of(), List.of());

    private static RunPolicy mode(String account, boolean polling, boolean stopped) {
        return new RunPolicy(account, 0, polling, stopped, false, 60, 600, 100, 2, 24, 2);
    }

    @Test
    void distinguishesPausesFromMissedPolls() {
        for (var mode : List.of(mode("", true, false), mode("1", false, false), mode("1", true, true))) {
            assertThat(monitor.detect(empty, List.of(), mode, 400000, 0, Set.of("wikiDE")))
                    .isEmpty();
        }
        assertThat(monitor.detect(empty, List.of(), active, 400000, 0, Set.of("wikiDE")))
                .containsOnlyKeys("stale", "wikiDE");
        var budget = new Gauge("X_BUDGET", BigDecimal.ONE, BigDecimal.ONE, Optional.empty());
        assertThat(monitor.detect(empty, List.of(budget), active, 400000, 0, Set.of()))
                .containsOnlyKeys("X_BUDGET_FULL");
    }

    @Test
    void preservesAlertsForActionableQueuesRegardlessOfPolling() {
        var run = new Poll(7, 300000, null, 1, 1, 1, "error", null);
        var data = new Snapshot(
                List.of(
                        new Count("inbox", 5, 0),
                        new Count("review", 5, 0),
                        new Count("cases", 2, 0),
                        new Count("posted", 7, 0)),
                List.of(run));
        var notBudget = new Gauge("DRAFTS_PER_DAY", BigDecimal.ONE, BigDecimal.ONE, Optional.empty());
        assertThat(monitor.detect(data, List.of(notBudget), active, 400000, 0, Set.of()))
                .containsExactlyInAnyOrderEntriesOf(Map.of("cases", "2", "backlog", "10", "pollError", "#7"));
        var success = new Poll(8, 300000, 400000L, 1, 1, 1, null, null);
        assertThat(monitor.detect(new Snapshot(List.of(), List.of(success)), List.of(), active, 400000, 0, Set.of()))
                .isEmpty();
    }
}
