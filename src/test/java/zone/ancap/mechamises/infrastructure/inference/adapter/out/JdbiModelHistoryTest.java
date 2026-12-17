package zone.ancap.mechamises.infrastructure.inference.adapter.out;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import org.junit.jupiter.api.Test;
import zone.ancap.mechamises.domain.inference.ModelAssignments;
import zone.ancap.mechamises.infrastructure.config.TestDatabase;

class JdbiModelHistoryTest {
    @Test
    void reconnectingUsesTheStoredSelection() {
        var db = TestDatabase.create();
        var defaults = new ModelAssignments("a", "b", "c", "c");
        var history = new JdbiModelHistory(db, defaults);
        assertThat(history.latest().models()).isEqualTo(defaults);
        var selected = new ModelAssignments("1", "2", "3", "4");
        history.save(0, selected, "operator", Instant.EPOCH);
        var reopened = new JdbiModelHistory(db, defaults);
        assertThat(reopened.latest().models()).isEqualTo(selected);
        assertThat(reopened.latest().version()).isOne();
    }
}
