package zone.ancap.mechamises.infrastructure.xaccount.adapter.out;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import org.jdbi.v3.core.Jdbi;
import org.junit.jupiter.api.Test;
import zone.ancap.mechamises.domain.xaccount.XAccount;
import zone.ancap.mechamises.domain.xaccount.XTokens;
import zone.ancap.mechamises.infrastructure.config.TestDatabase;

class JdbiConnectionsTest {

    private static final Instant EXPIRY = Instant.parse("2026-12-17T12:00:00Z");
    private static final Instant CONNECTED_AT = EXPIRY.minusSeconds(7200);
    private static final XAccount BOT = new XAccount("42", "mecha_mises");
    private static final XTokens TOKENS = new XTokens("secret-access", "secret-refresh", EXPIRY);

    private final Jdbi jdbi = TestDatabase.create();
    private final JdbiConnections connections = new JdbiConnections(jdbi, new TokenCipher("k".repeat(64)));

    @Test
    void remembersTheConnectedAccount() {
        assertThat(connections.account()).isEmpty();
        assertThat(connections.tokens()).isEmpty();

        connections.connect(BOT, TOKENS, CONNECTED_AT);

        assertThat(connections.account()).contains(BOT);
        assertThat(connections.tokens()).contains(TOKENS);
    }

    @Test
    void holdsOnlyOneAccountAtATime() {
        XAccount other = new XAccount("43", "other");
        connections.connect(BOT, TOKENS, CONNECTED_AT);

        connections.connect(other, TOKENS, CONNECTED_AT);

        assertThat(connections.account()).contains(other);
    }

    @Test
    void replacesTheTokensOfTheConnectedAccount() {
        XTokens renewed = new XTokens("access 2", "refresh 2", EXPIRY.plusSeconds(7200));
        connections.connect(BOT, TOKENS, CONNECTED_AT);

        connections.replaceTokens(renewed);

        assertThat(connections.account()).contains(BOT);
        assertThat(connections.tokens()).contains(renewed);
        assertThat(connections.connectedSince()).contains(CONNECTED_AT);
    }

    @Test
    void forgetsEverythingOnDisconnect() {
        connections.connect(BOT, TOKENS, CONNECTED_AT);

        connections.disconnect();

        assertThat(connections.account()).isEmpty();
        assertThat(connections.tokens()).isEmpty();
    }

    @Test
    void storesTheTokensOnlyEncrypted() {
        connections.connect(BOT, TOKENS, CONNECTED_AT);

        String row = jdbi.withHandle(handle -> handle.createQuery("SELECT * FROM x_connection")
                .mapToMap()
                .one()
                .toString());

        assertThat(row).contains("mecha_mises").doesNotContain("secret-access", "secret-refresh");
    }

    @Test
    void cannotReadTheTokensWithAnotherKeyButStillKnowsTheAccount() {
        connections.connect(BOT, TOKENS, CONNECTED_AT);

        var withOtherKey = new JdbiConnections(jdbi, new TokenCipher("x".repeat(64)));

        assertThat(withOtherKey.account()).contains(BOT);
        assertThatThrownBy(withOtherKey::tokens).isInstanceOf(IllegalStateException.class);
    }
}
