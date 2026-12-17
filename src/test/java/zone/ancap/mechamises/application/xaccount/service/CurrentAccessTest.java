package zone.ancap.mechamises.application.xaccount.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;
import zone.ancap.mechamises.application.xaccount.port.out.XSignIn;
import zone.ancap.mechamises.domain.xaccount.SignInAttempt;
import zone.ancap.mechamises.domain.xaccount.XAccount;
import zone.ancap.mechamises.domain.xaccount.XTokens;

class CurrentAccessTest {

    private static final Instant NOW = Instant.parse("2026-12-17T10:00:00Z");
    private static final XAccount BOT = new XAccount("42", "mecha_mises");
    private static final XTokens RENEWED = new XTokens("new access", "new refresh", NOW.plus(Duration.ofHours(2)));

    private final InMemoryConnections connections = new InMemoryConnections();
    private final RenewingSignIn signIn = new RenewingSignIn();
    private final CurrentAccess currentAccess =
            new CurrentAccess(connections, signIn, Clock.fixed(NOW, ZoneOffset.UTC));

    @Test
    void usesTheStoredTokenWhileItIsValid() {
        connections.connect(BOT, tokensValidFor(Duration.ofMinutes(6)), NOW);

        assertThat(currentAccess.token()).isEqualTo("old access");
        assertThat(signIn.renewals).isZero();
    }

    @Test
    void renewsATokenThatIsAboutToExpireAndStoresBothNewTokens() {
        connections.connect(BOT, tokensValidFor(Duration.ofMinutes(5)), NOW);

        assertThat(currentAccess.token()).isEqualTo("new access");
        assertThat(currentAccess.token()).isEqualTo("new access");
        assertThat(signIn.renewals).isEqualTo(1);
        assertThat(connections.tokens()).contains(RENEWED);
    }

    @Test
    void needsAConnectedAccount() {
        assertThatThrownBy(currentAccess::token).isInstanceOf(NotConnectedException.class);
    }

    private static XTokens tokensValidFor(Duration duration) {
        return new XTokens("old access", "old refresh", NOW.plus(duration));
    }

    private static class RenewingSignIn implements XSignIn {

        private int renewals;

        @Override
        public XTokens renew(String refreshToken) {
            assertThat(refreshToken).isEqualTo("old refresh");
            renewals++;
            return RENEWED;
        }

        @Override
        public SignInAttempt begin() {
            throw new UnsupportedOperationException();
        }

        @Override
        public XTokens redeem(String code, String codeVerifier) {
            throw new UnsupportedOperationException();
        }

        @Override
        public XAccount accountOf(XTokens tokens) {
            throw new UnsupportedOperationException();
        }
    }
}
