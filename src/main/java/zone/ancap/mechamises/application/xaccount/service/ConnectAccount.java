package zone.ancap.mechamises.application.xaccount.service;

import java.time.Clock;
import zone.ancap.mechamises.application.xaccount.port.out.Connections;
import zone.ancap.mechamises.application.xaccount.port.out.XSignIn;
import zone.ancap.mechamises.domain.xaccount.SignInAttempt;
import zone.ancap.mechamises.domain.xaccount.XAccount;
import zone.ancap.mechamises.domain.xaccount.XTokens;

/** Use case: an operator connects the bot to its account on X. */
public class ConnectAccount {

    private final XSignIn signIn;
    private final Connections connections;
    private final Clock clock;

    public ConnectAccount(XSignIn signIn, Connections connections, Clock clock) {
        this.signIn = signIn;
        this.connections = connections;
        this.clock = clock;
    }

    public SignInAttempt begin() {
        return signIn.begin();
    }

    public XAccount finish(SignInAttempt attempt, String code) {
        XTokens tokens = signIn.redeem(code, attempt.codeVerifier());
        XAccount account = signIn.accountOf(tokens);
        connections.connect(account, tokens, clock.instant());
        return account;
    }
}
