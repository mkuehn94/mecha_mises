package zone.ancap.mechamises.application.inference.service;

import static org.assertj.core.api.Assertions.*;

import java.time.*;
import java.util.ConcurrentModificationException;
import java.util.List;
import org.junit.jupiter.api.Test;
import zone.ancap.mechamises.application.inference.port.out.ModelHistory;
import zone.ancap.mechamises.domain.inference.ModelAssignments;

class ConfigureModelsTest {
    private static final Clock CLOCK = Clock.fixed(Instant.EPOCH, ZoneOffset.UTC);
    private final ModelAssignments defaults = new ModelAssignments("a", "b", "c", "d");
    private final ModelHistory history = new ModelHistory() {
        Version current = new Version(0, defaults);

        public Version latest() {
            return current;
        }

        public void save(long previous, ModelAssignments models, String by, Instant at) {
            assertThat(previous).isEqualTo(current.version());
            assertThat(by).isEqualTo("admin");
            assertThat(at).isEqualTo(CLOCK.instant());
            current = new Version(previous + 1, models);
        }
    };
    private List<String> ids;
    private final ConfigureModels subject = new ConfigureModels(
            () -> {
                if (ids == null) throw new ModelUnavailableException("offline");
                return ids;
            },
            history,
            CLOCK);

    @Test
    void forgetsOldProviderWhenSwitching() {
        ids = List.of("old-provider");
        subject.refresh();
        subject.forgetCatalog();
        ids = null;
        var result = subject.refresh();
        assertThat(result.ids()).isEmpty();
        assertThat(result.fetchedAt()).isNull();
    }

    @Test
    void neverReplacesAnUnavailableAssignedModel() {
        assertThat(subject.refresh().stale()).isTrue();
        ids = List.of("a", "b", "c");
        assertThat(subject.refresh().stale()).isFalse();
        ids = null;
        var result = subject.refresh();
        assertThat(result.stale()).isTrue();
        assertThat(result.ids()).containsExactly("a", "b", "c");
        assertThat(result.fetchedAt()).isEqualTo(CLOCK.instant());
        assertThat(result.current().models()).isEqualTo(defaults);
    }

    @Test
    void allowsKeepingOldIdsButRejectsNewUnknownIdsAndStaleForms() {
        ids = List.of("x", "y");
        subject.refresh();
        var assignments = new ModelAssignments("x", "x", "y", "d");
        subject.assign(0, assignments, "admin");
        assertThat(subject.current().models()).isEqualTo(assignments);
        assertThatThrownBy(() -> subject.assign(0, defaults, "admin"))
                .isInstanceOf(ConcurrentModificationException.class);
        assertThatThrownBy(() -> subject.assign(1, defaults, "admin")).isInstanceOf(IllegalArgumentException.class);
        ids = List.of("c", "d");
        subject.refresh();
        assertThatThrownBy(() -> subject.assign(1, new ModelAssignments("y", "x", "y", "d"), "admin"))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
