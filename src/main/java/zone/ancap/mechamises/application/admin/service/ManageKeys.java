package zone.ancap.mechamises.application.admin.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import zone.ancap.mechamises.application.admin.port.out.ApiKeys;
import zone.ancap.mechamises.domain.admin.ApiKey;
import zone.ancap.mechamises.domain.admin.ApiKey.Permission;

public class ManageKeys {
    public record Actor(String name, Optional<ApiKey> delegated) {
        public static Actor operator(String name) {
            return new Actor(name, Optional.empty());
        }

        public static Actor key(ApiKey key) {
            return new Actor("key:" + key.id(), Optional.of(key));
        }

        void check(ApiKey target, Instant now) {
            delegated.ifPresent(key -> {
                if (!key.activeAt(now) || !key.mayManage(target)) {
                    throw new SecurityException("Cannot delegate or modify this key");
                }
            });
        }
    }

    public record Issued(ApiKey key, String secret) {
        @Override
        public String toString() {
            return "Issued[" + key.id() + "]";
        }
    }

    private final ApiKeys keys;
    private final Clock clock;
    private final SecureRandom random = new SecureRandom();

    public ManageKeys(ApiKeys keys, Clock clock) {
        this.keys = keys;
        this.clock = clock;
    }

    public List<ApiKey> list() {
        return keys.all();
    }

    public Optional<ApiKey> authenticate(String token) {
        return keys.authenticate(digest(token), clock.instant());
    }

    public Issued create(Actor by, String name, Set<Permission> permissions, Instant expiresAt) {
        return issue(by, name, permissions, expiresAt, Optional.empty());
    }

    public Issued rotate(Actor by, UUID id) {
        ApiKey prior = get(id);
        return issue(by, prior.name(), prior.permissions(), prior.expiresAt(), Optional.of(id));
    }

    public void revoke(Actor by, UUID id) {
        Instant now = clock.instant();
        by.check(get(id), now);
        keys.revoke(id, by.name(), now);
    }

    private ApiKey get(UUID id) {
        return keys.all().stream()
                .filter(key -> key.id().equals(id))
                .findFirst()
                .orElseThrow();
    }

    private Issued issue(
            Actor by, String name, Set<Permission> permissions, Instant expiresAt, Optional<UUID> replacing) {
        byte[] entropy = new byte[32];
        random.nextBytes(entropy);
        String secret = "mm_" + Base64.getUrlEncoder().withoutPadding().encodeToString(entropy);
        Instant now = clock.instant().truncatedTo(ChronoUnit.MILLIS);
        ApiKey key = new ApiKey(
                UUID.randomUUID(),
                name,
                secret.substring(0, 11),
                permissions,
                by.name(),
                by.delegated().map(ApiKey::owner).orElse(by.name()),
                now,
                expiresAt.truncatedTo(ChronoUnit.MILLIS),
                null,
                null);
        by.check(key, now);
        keys.save(key, digest(secret), replacing);
        return new Issued(key, secret);
    }

    private static String digest(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
