package zone.ancap.mechamises.infrastructure.answering.adapter.out;

import static org.assertj.core.api.Assertions.*;

import java.time.Duration;
import java.util.ConcurrentModificationException;
import org.junit.jupiter.api.Test;
import zone.ancap.mechamises.domain.answering.RunPolicy;
import zone.ancap.mechamises.infrastructure.config.TestDatabase;

class JdbiOperationsTest {
    @Test
    void stopSurvivesAccountChangesAndRejectsStaleForms() {
        var db = TestDatabase.create();
        var ops = new JdbiOperations(db, true, Duration.ofMinutes(1), Duration.ofHours(1));
        assertThat(ops.current().automatic()).isFalse();
        db.useHandle(h -> h.execute("INSERT INTO x_connection VALUES (1,'71','u','a','b',1,1)"));
        var auto = new RunPolicy("71", 0, true, false, true, 60, 3600, 100, 5, 24, 5);
        ops.change(auto, "admin");
        var live = ops.current();
        assertThat(live.canPublishAutomatically(1)).isTrue();
        assertThat(live.canPublishAutomatically(0)).isFalse();
        ops.stop("admin");
        assertThat(ops.current().canPublishAutomatically(2)).isFalse();
        assertThatThrownBy(() -> ops.change(live, "admin")).isInstanceOf(ConcurrentModificationException.class);
        db.useHandle(h -> h.execute("UPDATE x_connection SET account_id='72'"));
        assertThat(ops.current().automatic()).isFalse();
        assertThat(ops.current().stopped()).isTrue();
    }
}
