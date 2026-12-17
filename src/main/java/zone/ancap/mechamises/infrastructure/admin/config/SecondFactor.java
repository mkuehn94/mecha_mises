package zone.ancap.mechamises.infrastructure.admin.config;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Clock;
import java.util.Locale;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.apache.commons.codec.binary.Base32;
import org.jdbi.v3.core.Jdbi;
import org.springframework.security.authentication.BadCredentialsException;

/** RFC 6238, six decimal digits, 30 second time steps. One operator per installation. */
public final class SecondFactor {
    private final Jdbi db;
    private final Clock clock;
    private final byte[] key;

    public SecondFactor(String seed, Jdbi db, Clock clock) {
        this.db = db;
        this.clock = clock;
        String canonical = seed.strip().toUpperCase(Locale.ROOT);
        if (!seed.isEmpty() && !canonical.matches("[A-Z2-7]{32}"))
            throw new IllegalStateException("ADMIN_TOTP_SECRET must contain 32 Base32 characters");
        key = Base32.builder().get().decode(canonical);
    }

    public boolean required() {
        return key.length > 0;
    }

    public void verify(String user, String code) {
        if (!required()) return;
        if (code == null || !code.matches("[0-9]{6}")) throw invalid();
        long step = clock.instant().getEpochSecond() / 30;
        for (long candidate = step - 1; candidate <= step + 1; candidate++) {
            if (matches(candidate, code) && consume(user, candidate)) return;
        }
        throw invalid();
    }

    private BadCredentialsException invalid() {
        return new BadCredentialsException("Invalid credentials");
    }

    private boolean consume(String user, long step) {
        return db.withHandle(h -> h.execute("""
            INSERT INTO consumed_code(username,time_step) VALUES (?,?)
            ON CONFLICT(username) DO UPDATE SET time_step=excluded.time_step
            WHERE consumed_code.time_step<excluded.time_step
            """, user, step) == 1);
    }

    private boolean matches(long step, String code) {
        return MessageDigest.isEqual(
                generate(step).getBytes(StandardCharsets.US_ASCII), code.getBytes(StandardCharsets.US_ASCII));
    }

    String generate(long step) {
        try {
            var mac = Mac.getInstance("HmacSHA1");
            mac.init(new SecretKeySpec(key, "HmacSHA1"));
            byte[] digest = mac.doFinal(ByteBuffer.allocate(8).putLong(step).array());
            int offset = digest[digest.length - 1] & 15;
            int value = ByteBuffer.wrap(digest).getInt(offset) & 0x7fffffff;
            return String.format(Locale.ROOT, "%06d", value % 1000000);
        } catch (GeneralSecurityException unavailable) {
            throw new IllegalStateException(unavailable);
        }
    }
}
