package zone.ancap.mechamises.application.xaccount.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.net.URI;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;
import zone.ancap.mechamises.application.xaccount.port.out.XSignIn;
import zone.ancap.mechamises.domain.xaccount.SignInAttempt;
import zone.ancap.mechamises.domain.xaccount.XAccount;
import zone.ancap.mechamises.domain.xaccount.XTokens;

class ConnectAccountTest {
    private static final Instant NOW = Instant.parse("2026-12-17T10:00:00Z");
    private static final SignInAttempt ATTEMPT =
            new SignInAttempt(URI.create("https://example.org/signin"), "state", "verifier");
    private static final XTokens TOKENS = new XTokens("access", "refresh", NOW.plusSeconds(7200));
    private final InMemoryConnections connections = new InMemoryConnections();
    private final XSignIn signIn = mock(XSignIn.class);
    private final ConnectAccount connect = new ConnectAccount(signIn, connections, Clock.fixed(NOW, ZoneOffset.UTC));

    @Test
    void connectsOnlyOnceTheAccountHasBeenIdentified() {
        var account = new XAccount("42", "bot");
        when(signIn.begin()).thenReturn(ATTEMPT);
        when(signIn.redeem("code", "verifier")).thenReturn(TOKENS);
        when(signIn.accountOf(TOKENS)).thenReturn(account);

        SignInAttempt attempt = connect.begin();
        assertThat(attempt).isEqualTo(ATTEMPT);
        assertThat(connections.tokens()).isEmpty();
        assertThat(connect.finish(attempt, "code")).isEqualTo(account);

        assertThat(connections.account()).contains(account);
        assertThat(connections.tokens()).contains(TOKENS);
        assertThat(connections.connectedSince()).contains(NOW);
    }

    @Test
    void refusesToConnectWhenCodeRedemptionFails() {
        var problem = new XRefusedException("Code rejected", new IllegalArgumentException());
        when(signIn.redeem("invalid", "verifier")).thenThrow(problem);

        assertThatThrownBy(() -> connect.finish(ATTEMPT, "invalid")).isSameAs(problem);
        assertThat(connections.account()).isEmpty();
        assertThat(connections.tokens()).isEmpty();
        assertThat(connections.connectedSince()).isEmpty();
    }

    @Test
    void preservesExistingConnectionIfAccountLookupFails() {
        var existing = new XAccount("73", "previous");
        var oldTokens = new XTokens("old", "old-refresh", NOW.plusSeconds(600));
        var since = NOW.minusSeconds(1200);
        connections.connect(existing, oldTokens, since);
        var problem = new XUnavailableException("Account lookup failed", new IOException());
        when(signIn.redeem("code", "verifier")).thenReturn(TOKENS);
        when(signIn.accountOf(TOKENS)).thenThrow(problem);

        assertThatThrownBy(() -> connect.finish(ATTEMPT, "code")).isSameAs(problem);

        assertThat(connections.account()).contains(existing);
        assertThat(connections.tokens()).contains(oldTokens);
        assertThat(connections.connectedSince()).contains(since);
    }
}
