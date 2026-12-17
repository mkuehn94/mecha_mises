package zone.ancap.mechamises.infrastructure.admin.adapter.in;

import static org.assertj.core.api.Assertions.*;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import zone.ancap.mechamises.application.admin.service.ManageKeys;
import zone.ancap.mechamises.domain.admin.Account;
import zone.ancap.mechamises.domain.admin.ApiKey.Permission;
import zone.ancap.mechamises.infrastructure.admin.adapter.out.JdbiAccounts;
import zone.ancap.mechamises.infrastructure.admin.adapter.out.JdbiApiKeys;
import zone.ancap.mechamises.infrastructure.config.TestDatabase;

class FirstApiKeyTest {
    @Test
    void requiresExistingOperatorAndOnlyIssuesOnceEvenWhenRevoked() {
        var db = TestDatabase.create();
        var encoder = PasswordEncoderFactories.createDelegatingPasswordEncoder();
        new JdbiAccounts(db).save(new Account("owner", encoder.encode("sample password")));
        var clock = Clock.fixed(Instant.parse("2026-01-02T03:04:05Z"), ZoneOffset.UTC);
        var cli = new FirstApiKey(db, clock);
        assertThatThrownBy(() -> cli.issue("owner", "incorrect", Set.of(Permission.READ), 7))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> cli.issue("owner", "sample password", Set.of(Permission.READ), 0))
                .isInstanceOf(IllegalArgumentException.class);
        var issued = cli.issue("owner", "sample password", Set.of(Permission.READ), 7);
        var keys = new ManageKeys(new JdbiApiKeys(db), clock);
        var key = keys.authenticate(issued.secret()).orElseThrow();
        assertThat(key.permissions()).containsExactly(Permission.READ);
        assertThat(key.expiresAt()).isEqualTo(Instant.parse("2026-01-09T03:04:05Z"));
        keys.revoke(ManageKeys.Actor.operator("owner"), key.id());
        assertThatThrownBy(() -> cli.issue("owner", "sample password", Set.of(Permission.READ), 7))
                .isInstanceOf(IllegalStateException.class);
    }
}
