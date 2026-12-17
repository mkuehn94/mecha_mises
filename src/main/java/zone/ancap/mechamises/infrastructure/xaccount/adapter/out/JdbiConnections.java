package zone.ancap.mechamises.infrastructure.xaccount.adapter.out;

import java.time.Instant;
import java.util.Optional;
import org.jdbi.v3.core.Jdbi;
import zone.ancap.mechamises.application.xaccount.port.out.Connections;
import zone.ancap.mechamises.application.xaccount.service.AccountSession;
import zone.ancap.mechamises.domain.xaccount.XAccount;
import zone.ancap.mechamises.domain.xaccount.XTokens;

/** Stores the connected account in the database, with its tokens encrypted. */
public class JdbiConnections implements Connections {

    private final Jdbi jdbi;
    private final TokenCipher cipher;

    public JdbiConnections(Jdbi jdbi, TokenCipher cipher) {
        this.jdbi = jdbi;
        this.cipher = cipher;
    }

    @Override
    public void connect(XAccount account, XTokens tokens, Instant at) {
        try (var session = AccountSession.change()) {
            jdbi.useHandle(handle -> handle.createUpdate("""
                        INSERT OR REPLACE INTO x_connection
                            (id, account_id, username, encrypted_access_token, encrypted_refresh_token, expires_at,
                             connected_at)
                        VALUES (1, :accountId, :username, :accessToken, :refreshToken, :expiresAt, :connectedAt)
                        """)
                    .bind("accountId", account.id())
                    .bind("username", account.username())
                    .bind("connectedAt", at.toEpochMilli())
                    .bind("accessToken", cipher.encrypt(tokens.accessToken()))
                    .bind("refreshToken", cipher.encrypt(tokens.refreshToken()))
                    .bind("expiresAt", tokens.expiresAt().toEpochMilli())
                    .execute());
        }
    }

    @Override
    public void replaceTokens(XTokens tokens) {
        jdbi.useHandle(handle -> handle.createUpdate("""
                        UPDATE x_connection
                        SET encrypted_access_token = :accessToken,
                            encrypted_refresh_token = :refreshToken,
                            expires_at = :expiresAt
                        """)
                .bind("accessToken", cipher.encrypt(tokens.accessToken()))
                .bind("refreshToken", cipher.encrypt(tokens.refreshToken()))
                .bind("expiresAt", tokens.expiresAt().toEpochMilli())
                .execute());
    }

    @Override
    public void disconnect() {
        try (var session = AccountSession.change()) {
            jdbi.useHandle(handle -> handle.execute("DELETE FROM x_connection"));
        }
    }

    @Override
    public Optional<XAccount> account() {
        return jdbi.withHandle(handle -> handle.createQuery("SELECT account_id, username FROM x_connection")
                .map((row, context) -> new XAccount(row.getString("account_id"), row.getString("username")))
                .findOne());
    }

    @Override
    public Optional<Instant> connectedSince() {
        return jdbi.withHandle(handle -> handle.createQuery("SELECT connected_at FROM x_connection")
                .mapTo(Long.class)
                .findOne()
                .map(Instant::ofEpochMilli));
    }

    @Override
    public Optional<XTokens> tokens() {
        return jdbi.withHandle(handle -> handle.createQuery("SELECT * FROM x_connection")
                .map((row, context) -> new XTokens(
                        cipher.decrypt(row.getString("encrypted_access_token")),
                        cipher.decrypt(row.getString("encrypted_refresh_token")),
                        Instant.ofEpochMilli(row.getLong("expires_at"))))
                .findOne());
    }
}
