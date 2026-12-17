package zone.ancap.mechamises.infrastructure.admin.adapter.in;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.context.support.StaticMessageSource;
import zone.ancap.mechamises.application.admin.port.in.Activity;
import zone.ancap.mechamises.application.answering.port.in.Operations;
import zone.ancap.mechamises.domain.admin.AlertRules;
import zone.ancap.mechamises.domain.answering.RunPolicy;
import zone.ancap.mechamises.infrastructure.admin.adapter.out.JdbiAlerts;
import zone.ancap.mechamises.infrastructure.config.TestDatabase;

class AlertMonitorTest {
    @Test
    void retriesFailedDeliveriesAndStopsAfterFirstConfirmation() {
        var alerts = new JdbiAlerts(TestDatabase.create(), "x".repeat(32));
        alerts.change(0, "-123", "123:token_mock", new AlertRules(90, 20, 5, Set.of(AlertRules.Route.CASES)), "admin");
        var activity = mock(Activity.class);
        var operations = mock(Operations.class);
        when(operations.current()).thenReturn(new RunPolicy("1", 0, true, false, false, 60, 600, 50, 5, 24, 1));
        when(activity.snapshot())
                .thenReturn(new Activity.Snapshot(List.of(new Activity.Count("cases", 4, 10)), List.of()));
        var sent = new ArrayList<String>();
        var monitor = new AlertMonitor(
                alerts,
                activity,
                List::of,
                operations,
                (revision, text) -> {
                    sent.add(text);
                    return sent.size() > 1;
                },
                new StaticMessageSource());
        monitor.tick();
        assertThat(alerts.active().getFirst().delivered()).isNull();
        monitor.tick();
        monitor.tick();
        assertThat(sent).hasSize(2).allMatch(text -> text.endsWith("cases 4"));
        assertThat(alerts.active().getFirst().delivered()).isNotNull();
    }
}
