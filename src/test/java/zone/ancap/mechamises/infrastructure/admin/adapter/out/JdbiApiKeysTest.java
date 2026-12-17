package zone.ancap.mechamises.infrastructure.admin.adapter.out;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Set;
import org.junit.jupiter.api.Test;
import zone.ancap.mechamises.application.admin.service.ManageKeys;
import zone.ancap.mechamises.application.admin.service.ManageKeys.Actor;
import zone.ancap.mechamises.domain.admin.ApiKey.Permission;
import zone.ancap.mechamises.infrastructure.config.TestDatabase;

class JdbiApiKeysTest {
    @Test
    void rotatesOnlyAnActiveKeyAndRejectsItAtExpiry() {
        var store = new JdbiApiKeys(TestDatabase.create());
        Instant now = Instant.parse("2026-01-01T10:00:00Z");
        Instant until = now.plusSeconds(60);
        var keys = new ManageKeys(store, Clock.fixed(now, ZoneOffset.UTC));
        var admin = Actor.operator("alice");
        var first = keys.create(admin, "test", Set.of(Permission.KEYS), until);
        assertThat(keys.authenticate(first.secret()).orElseThrow().lastUsedAt()).isEqualTo(now);
        var next = keys.rotate(admin, first.key().id());
        assertThat(keys.authenticate(first.secret())).isEmpty();
        assertThatThrownBy(() -> keys.rotate(admin, first.key().id())).isInstanceOf(IllegalArgumentException.class);
        assertThat(keys.list()).hasSize(2);
        assertThat(keys.authenticate(next.secret())).isPresent();
        var later = new ManageKeys(store, Clock.fixed(until, ZoneOffset.UTC));
        assertThat(later.authenticate(next.secret())).isEmpty();
    }
}
