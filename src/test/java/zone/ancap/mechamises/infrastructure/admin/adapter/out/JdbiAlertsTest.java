package zone.ancap.mechamises.infrastructure.admin.adapter.out;

import static org.assertj.core.api.Assertions.*;

import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import zone.ancap.mechamises.application.admin.port.in.Alerts.Incident;
import zone.ancap.mechamises.domain.admin.AlertRules;
import zone.ancap.mechamises.infrastructure.config.TestDatabase;

class JdbiAlertsTest {
    @Test
    void mergesDuplicatesAndKeepsAcknowledgedIncidentsVisibleUntilRecovery() {
        var db = TestDatabase.create();
        var alerts = new JdbiAlerts(db, "a".repeat(32));
        alerts.reconcile(Map.of("cases", "1"));
        long first = alerts.active().getFirst().id();
        alerts.acknowledge(first);
        alerts.delivered(first);
        alerts.reconcile(Map.of("cases", "2", "outage", ""));
        var persisted = new JdbiAlerts(db, "a".repeat(32));
        assertThat(persisted.active())
                .hasSize(2)
                .filteredOn(i -> i.id() == first)
                .singleElement()
                .satisfies(i -> {
                    assertThat(i.acknowledged()).isNotNull();
                    assertThat(i.delivered()).isNotNull();
                    assertThat(i.detail()).isEqualTo("2");
                });
        alerts.reconcile(Map.of("outage", ""));
        assertThat(alerts.history()).extracting(Incident::id).containsExactly(first);
        assertThat(alerts.active()).extracting(Incident::code).containsExactly("outage");
    }

    @Test
    void encryptsTokensAndRejectsStaleUpdates() {
        var db = TestDatabase.create();
        var alerts = new JdbiAlerts(db, "a".repeat(32));
        var rules = new AlertRules(85, 10, 5, Set.of(AlertRules.Route.OUTAGE));
        alerts.change(0, "-123", "123:fake_test_only", rules, "test");
        assertThat(alerts.current().rules()).isEqualTo(rules);
        assertThat(alerts.current().configured()).isTrue();
        String stored = db.withHandle(h -> h.createQuery("SELECT encrypted_token FROM alert_settings")
                .mapTo(String.class)
                .one());
        assertThat(stored).doesNotContain("fake_test_only");
        assertThat(alerts.secret(1)).isEqualTo("123:fake_test_only");
        assertThatThrownBy(() -> alerts.change(0, "-123", "", rules, "test"))
                .isInstanceOf(java.util.ConcurrentModificationException.class);
    }
}
