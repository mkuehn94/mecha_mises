package zone.ancap.mechamises.xaccount.application;

import zone.ancap.mechamises.xaccount.domain.SignInAttempt;
import zone.ancap.mechamises.xaccount.domain.XAccount;
import zone.ancap.mechamises.xaccount.domain.XTokens;

/** Use case: an operator connects the bot to its account on X. */
public class ConnectAccount {

    private final XSignIn signIn;
    private final Connections connections;

    public ConnectAccount(XSignIn signIn, Connections connections) {
        this.signIn = signIn;
        this.connections = connections;
    }

    public SignInAttempt begin() {
        return signIn.begin();
    }

    public XAccount finish(SignInAttempt attempt, String code) {
        XTokens tokens = signIn.redeem(code, attempt.codeVerifier());
        XAccount account = signIn.accountOf(tokens);
        connections.connect(account, tokens);
        return account;
    }
}
