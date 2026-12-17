package zone.ancap.mechamises.application.admin.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.anyString;
import static org.mockito.Mockito.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import zone.ancap.mechamises.application.admin.port.out.ApiKeys;
import zone.ancap.mechamises.application.admin.service.ManageKeys.Actor;
import zone.ancap.mechamises.domain.admin.ApiKey.Permission;

class ManageKeysTest {
    private static final Instant NOW = Instant.parse("2026-01-11T00:00:00Z");
    private static final Instant UNTIL = NOW.plusSeconds(60);
    private static final Actor ADMIN = Actor.operator("admin");
    private final ApiKeys db = mock(ApiKeys.class);
    private final ManageKeys keys = new ManageKeys(db, Clock.fixed(NOW, ZoneOffset.UTC));

    @Test
    void delegatesOnlyTheOwnersPermissionsAndLifetime() {
        var parent = keys.create(ADMIN, "parent", Set.of(Permission.KEYS, Permission.READ), UNTIL);
        var actor = Actor.key(parent.key());
        var read = Set.of(Permission.READ);
        var child = keys.create(actor, "child", read, UNTIL);
        assertThat(child.key().owner()).isEqualTo("admin");
        assertThat(child.key().createdBy()).isEqualTo(parent.key().actorName());
        assertThat(child.toString()).doesNotContain(child.secret());
        assertThatThrownBy(() -> keys.create(actor, "x", read, UNTIL.plusMillis(1)))
                .isInstanceOf(SecurityException.class);
        assertThatThrownBy(() -> keys.create(actor, "x", Set.of(Permission.PUBLISH), UNTIL))
                .isInstanceOf(SecurityException.class);
        var later = new ManageKeys(db, Clock.fixed(UNTIL, ZoneOffset.UTC));
        assertThatThrownBy(() -> later.create(actor, "x", read, UNTIL.plusSeconds(10)))
                .isInstanceOf(SecurityException.class);
    }

    @Test
    void rotatesAndRevokesById() {
        var first = keys.create(ADMIN, "first", Set.of(Permission.READ), UNTIL);
        var id = first.key().id();
        when(db.all()).thenReturn(List.of(first.key()));
        assertThat(keys.list()).containsExactly(first.key());
        var next = keys.rotate(ADMIN, id);
        assertThat(next.secret()).isNotEqualTo(first.secret());
        verify(db).save(eq(next.key()), anyString(), eq(Optional.of(id)));
        keys.revoke(ADMIN, id);
        verify(db).revoke(id, "admin", NOW);
        assertThatThrownBy(() -> keys.revoke(ADMIN, UUID.randomUUID()))
                .isInstanceOf(java.util.NoSuchElementException.class);
        assertThat(keys.authenticate("missing")).isEmpty();
    }
}
