package zone.ancap.mechamises.xaccount.application;

import java.time.Instant;
import java.util.Optional;
import zone.ancap.mechamises.xaccount.domain.XAccount;
import zone.ancap.mechamises.xaccount.domain.XTokens;

/** Port: remembers the one account the bot is connected to. */
public interface Connections {

    /** Replaces the connected account, if there is one. */
    void connect(XAccount account, XTokens tokens, Instant at);

    void replaceTokens(XTokens tokens);

    void disconnect();

    Optional<XAccount> account();

    Optional<Instant> connectedSince();

    Optional<XTokens> tokens();
}
