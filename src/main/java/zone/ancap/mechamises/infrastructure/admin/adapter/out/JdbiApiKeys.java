package zone.ancap.mechamises.infrastructure.admin.adapter.out;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import org.jdbi.v3.core.Handle;
import org.jdbi.v3.core.Jdbi;
import org.jdbi.v3.core.statement.StatementContext;
import zone.ancap.mechamises.application.admin.port.out.ApiKeys;
import zone.ancap.mechamises.domain.admin.ApiKey;
import zone.ancap.mechamises.domain.admin.ApiKey.Permission;

public class JdbiApiKeys implements ApiKeys {
    private final Jdbi db;

    public JdbiApiKeys(Jdbi db) {
        this.db = db;
    }

    @Override
    public List<ApiKey> all() {
        return db.withHandle(h -> h.createQuery("SELECT * FROM api_key ORDER BY created_at DESC")
                .map(JdbiApiKeys::read)
                .list());
    }

    @Override
    public Optional<ApiKey> authenticate(String digest, Instant now) {
        return db.withHandle(h -> h.createQuery("""
            UPDATE api_key SET last_used_at = :now
            WHERE digest = :digest AND revoked_at IS NULL AND expires_at > :now
            RETURNING *
            """)
                .bind("now", now.toEpochMilli())
                .bind("digest", digest)
                .map(JdbiApiKeys::read)
                .findOne());
    }

    @Override
    public void save(ApiKey key, String digest, Optional<UUID> replacing) {
        db.useTransaction(h -> {
            replacing.ifPresent(id -> revoke(h, id, key.createdBy(), key.createdAt()));
            h.createUpdate("""
                INSERT INTO api_key(id,name,prefix,digest,permissions,created_by,owner,created_at,expires_at)
                VALUES(:id,:name,:prefix,:digest,:permissions,:creator,:owner,:created,:expiry)
                """)
                    .bind("id", key.id().toString())
                    .bind("name", key.name())
                    .bind("prefix", key.prefix())
                    .bind("digest", digest)
                    .bind(
                            "permissions",
                            key.permissions().stream().map(Enum::name).sorted().collect(Collectors.joining(",")))
                    .bind("creator", key.createdBy())
                    .bind("owner", key.owner())
                    .bind("created", key.createdAt().toEpochMilli())
                    .bind("expiry", key.expiresAt().toEpochMilli())
                    .execute();
        });
    }

    @Override
    public void revoke(UUID id, String by, Instant at) {
        db.useHandle(h -> revoke(h, id, by, at));
    }

    private static void revoke(Handle h, UUID id, String by, Instant at) {
        int changed = h.createUpdate("""
            UPDATE api_key SET revoked_at = :now, revoked_by = :by
            WHERE id = :id AND revoked_at IS NULL AND expires_at > :now
            """)
                .bind("now", at.toEpochMilli())
                .bind("by", by)
                .bind("id", id.toString())
                .execute();
        if (changed != 1) throw new IllegalArgumentException("Inactive key");
    }

    private static ApiKey read(ResultSet row, StatementContext ignored) throws SQLException {
        var permissions = Arrays.stream(row.getString("permissions").split(","))
                .map(Permission::valueOf)
                .collect(Collectors.toSet());
        return new ApiKey(
                UUID.fromString(row.getString("id")),
                row.getString("name"),
                row.getString("prefix"),
                permissions,
                row.getString("created_by"),
                row.getString("owner"),
                instant(row, "created_at"),
                instant(row, "expires_at"),
                instant(row, "last_used_at"),
                instant(row, "revoked_at"));
    }

    private static Instant instant(ResultSet row, String name) throws SQLException {
        long value = row.getLong(name);
        return row.wasNull() ? null : Instant.ofEpochMilli(value);
    }
}
