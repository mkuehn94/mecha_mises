package zone.ancap.mechamises.xaccount.application;

import java.util.Optional;
import zone.ancap.mechamises.xaccount.domain.XAccount;
import zone.ancap.mechamises.xaccount.domain.XTokens;

/** Port: remembers the one account the bot is connected to. */
public interface Connections {

    /** Replaces the connected account, if there is one. */
    void connect(XAccount account, XTokens tokens);

    void replaceTokens(XTokens tokens);

    void disconnect();

    Optional<XAccount> account();

    Optional<XTokens> tokens();
}
