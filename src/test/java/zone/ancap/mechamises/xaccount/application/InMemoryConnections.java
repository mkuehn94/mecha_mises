package zone.ancap.mechamises.xaccount.application;

import java.time.Instant;
import java.util.Optional;
import zone.ancap.mechamises.xaccount.domain.XAccount;
import zone.ancap.mechamises.xaccount.domain.XTokens;

class InMemoryConnections implements Connections {

    private XAccount account;
    private XTokens tokens;
    private Instant connectedSince;

    @Override
    public void connect(XAccount newAccount, XTokens newTokens, Instant at) {
        account = newAccount;
        connectedSince = at;
        tokens = newTokens;
    }

    @Override
    public void replaceTokens(XTokens newTokens) {
        tokens = newTokens;
    }

    @Override
    public void disconnect() {
        account = null;
        tokens = null;
    }

    @Override
    public Optional<XAccount> account() {
        return Optional.ofNullable(account);
    }

    @Override
    public Optional<Instant> connectedSince() {
        return Optional.ofNullable(connectedSince);
    }

    @Override
    public Optional<XTokens> tokens() {
        return Optional.ofNullable(tokens);
    }
}
