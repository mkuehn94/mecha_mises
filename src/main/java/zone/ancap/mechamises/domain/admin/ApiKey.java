package zone.ancap.mechamises.domain.admin;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;

/** Metadata safe to display. The secret and its verifier never appear here. */
public record ApiKey(
        UUID id,
        String name,
        String prefix,
        Set<Permission> permissions,
        String createdBy,
        String owner,
        Instant createdAt,
        Instant expiresAt,
        Instant lastUsedAt,
        Instant revokedAt)
        implements java.security.Principal {
    @Override
    public String getName() {
        return "key:" + id;
    }

    public enum Permission {
        READ,
        REVIEW,
        PUBLISH,
        OPERATE,
        CONFIGURE,
        KEYS
    }

    public ApiKey {
        permissions = Set.copyOf(permissions);
        if (name == null || name.isBlank() || name.length() > 80 || permissions.isEmpty()) {
            throw new IllegalArgumentException("Invalid name or permissions");
        }
        if (expiresAt == null || !expiresAt.isAfter(createdAt)) {
            throw new IllegalArgumentException("An expiry date in the future is required");
        }
    }

    public boolean activeAt(Instant now) {
        return revokedAt == null && now.isBefore(expiresAt);
    }

    public boolean mayManage(ApiKey other) {
        return permissions.contains(Permission.KEYS)
                && permissions.containsAll(other.permissions)
                && !other.expiresAt.isAfter(expiresAt);
    }
}
