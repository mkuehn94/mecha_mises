package zone.ancap.mechamises.infrastructure.xaccount.config;

import java.net.URI;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** How the bot identifies itself to X as an app. */
@ConfigurationProperties("mecha-mises.x")
public record XProperties(
        String clientId, String clientSecret, String tokenEncryptionKey, URI callbackUrl, URI apiUrl) {

    private static final int MIN_KEY_LENGTH = 32;

    /** Whether everything is there that signing in needs. */
    public boolean isComplete() {
        return !clientId.isEmpty() && !clientSecret.isEmpty() && tokenEncryptionKey.length() >= MIN_KEY_LENGTH;
    }
}
