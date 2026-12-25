package zone.ancap.mechamises.infrastructure.admin.adapter.out;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;
import org.jdbi.v3.core.Jdbi;

/**
 * Remembers the browsers that signed in. Every use starts the week anew; after a week without use the browser has to
 * sign in again. The database holds only a digest of each token, so a copy of it lets nobody in.
 */
public class JdbiRememberedLogins {

    public static final Duration LIFETIME = Duration.ofDays(7);

    /** A page loads several files at once. Writing at most once a minute keeps the week accurate to that minute. */
    private static final Duration PRECISION = Duration.ofMinutes(1);

    private static final SecureRandom RANDOM = new SecureRandom();

    /**
     * @param extended whether this use moved the end of the week, so that the browser needs to hear about it
     */
    public record Renewal(String username, boolean extended) {}

    private final Jdbi db;
    private final Clock clock;

    public JdbiRememberedLogins(Jdbi db, Clock clock) {
        this.db = db;
        this.clock = clock;
    }

    /** Returns the token for the browser. It cannot be read again later. */
    public String issue(String username) {
        byte[] secret = new byte[32];
        RANDOM.nextBytes(secret);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(secret);
        long now = clock.millis();
        db.useHandle(h -> {
            h.execute("DELETE FROM remembered_login WHERE expires_at <= ?", now);
            h.execute(
                    "INSERT INTO remembered_login(digest,username,expires_at) VALUES (?,?,?)",
                    digest(token),
                    username,
                    now + LIFETIME.toMillis());
        });
        return token;
    }

    /** Returns who the token belongs to and starts its week anew, or nothing if it is unknown or too old. */
    public Optional<Renewal> renew(String token) {
        long now = clock.millis();
        long end = now + LIFETIME.toMillis();
        String digest = digest(token);
        return db.withHandle(h -> {
            boolean extended = h.execute(
                            "UPDATE remembered_login SET expires_at=? WHERE digest=? AND expires_at>? AND expires_at<=?",
                            end,
                            digest,
                            now,
                            end - PRECISION.toMillis())
                    == 1;
            return h.createQuery("SELECT username FROM remembered_login WHERE digest=? AND expires_at>?")
                    .bind(0, digest)
                    .bind(1, now)
                    .mapTo(String.class)
                    .findOne()
                    .map(username -> new Renewal(username, extended));
        });
    }

    public void revoke(String token) {
        db.useHandle(h -> h.execute("DELETE FROM remembered_login WHERE digest=?", digest(token)));
    }

    private static String digest(String token) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException(impossible);
        }
    }
}
