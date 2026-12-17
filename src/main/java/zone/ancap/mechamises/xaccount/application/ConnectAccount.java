package zone.ancap.mechamises.xaccount.application;

import java.time.Clock;
import zone.ancap.mechamises.xaccount.domain.SignInAttempt;
import zone.ancap.mechamises.xaccount.domain.XAccount;
import zone.ancap.mechamises.xaccount.domain.XTokens;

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
