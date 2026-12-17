package zone.ancap.mechamises.application.xaccount.service;

import java.time.Clock;
import zone.ancap.mechamises.application.xaccount.port.out.Connections;
import zone.ancap.mechamises.application.xaccount.port.out.XSignIn;
import zone.ancap.mechamises.domain.xaccount.XTokens;

/** Use case: provides a valid access token whenever the bot wants to talk to X. */
public class CurrentAccess {

    private final Connections connections;
    private final XSignIn signIn;
    private final Clock clock;

    public CurrentAccess(Connections connections, XSignIn signIn, Clock clock) {
        this.connections = connections;
        this.signIn = signIn;
        this.clock = clock;
    }

    /**
     * Returns the access token, renewed if necessary. Only one caller at a time, because a refresh token may work only
     * once.
     */
    public synchronized String token() {
        try (var session = AccountSession.use()) {
            XTokens tokens = connections.tokens().orElseThrow(NotConnectedException::new);
            if (tokens.needRenewal(clock.instant())) {
                tokens = signIn.renew(tokens.refreshToken());
                connections.replaceTokens(tokens);
            }
            return tokens.accessToken();
        }
    }
}
