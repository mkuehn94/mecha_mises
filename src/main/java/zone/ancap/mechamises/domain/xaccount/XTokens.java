package zone.ancap.mechamises.domain.xaccount;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;

/**
 * What lets the bot act as its account.
 *
 * @param accessToken sent with every request; valid for about two hours
 * @param refreshToken exchanged for new tokens when the access token runs out
 */
public record XTokens(String accessToken, String refreshToken, Instant expiresAt) {

    /** Renewing a little early keeps a token from running out on its way to X. */
    private static final Duration SAFETY_MARGIN = Duration.ofMinutes(5);

    public XTokens {
        Objects.requireNonNull(accessToken, "accessToken");
        Objects.requireNonNull(refreshToken, "refreshToken");
        Objects.requireNonNull(expiresAt, "expiresAt");
    }

    public boolean needRenewal(Instant now) {
        return !now.isBefore(expiresAt.minus(SAFETY_MARGIN));
    }

    /** Keeps the tokens out of logs. */
    @Override
    public String toString() {
        return "XTokens[expiresAt=" + expiresAt + "]";
    }
}
