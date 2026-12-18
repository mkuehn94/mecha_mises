package zone.ancap.mechamises.infrastructure.knowledge.adapter.out;

import java.net.URI;
import java.time.Instant;
import java.util.*;
import org.jdbi.v3.core.Jdbi;
import org.springframework.security.crypto.encrypt.Encryptors;
import org.springframework.security.crypto.encrypt.TextEncryptor;
import zone.ancap.mechamises.domain.knowledge.WikiServer;
import zone.ancap.mechamises.domain.knowledge.WikiServer.Language;
import zone.ancap.mechamises.domain.knowledge.WikiServer.Protocol;
import zone.ancap.mechamises.infrastructure.knowledge.config.WikiProperties;

public final class JdbiWikiServers {
    private final Jdbi db;
    private final WikiProperties properties;
    private final String encryptionKey;

    public JdbiWikiServers(Jdbi db, WikiProperties properties, String encryptionKey) {
        this.db = db;
        this.properties = properties;
        this.encryptionKey = encryptionKey;
    }

    public record Connection(long version, WikiServer server, String key) {
        @Override
        public String toString() {
            return server.toString();
        }
    }

    public Connection active(Language language) {
        var rest = connection(language, Protocol.REST);
        return rest.server().enabled() ? rest : connection(language, Protocol.MCP);
    }

    public Connection connection(Language language, Protocol protocol) {
        return db.withHandle(h -> h.createQuery(
                        "SELECT * FROM wiki_server WHERE language=:language AND protocol=:protocol")
                .bind("language", language.name())
                .bind("protocol", protocol.name())
                .map((r, ctx) -> {
                    var server = new WikiServer(
                            language,
                            protocol,
                            r.getBoolean("enabled"),
                            URI.create(r.getString("endpoint")),
                            r.getInt("timeout_seconds"),
                            r.getInt("max_hits"),
                            r.getInt("max_passages"),
                            new HashSet<>(
                                    r.getString("ignored_headings").lines().toList()));
                    String cipher = r.getString("encrypted_key");
                    return new Connection(
                            r.getLong("version"),
                            server,
                            cipher == null ? defaultKey(server) : encryptor().decrypt(cipher));
                })
                .findOne()
                .orElseGet(() -> defaults(language, protocol)));
    }

    private Connection defaults(Language language, Protocol protocol) {
        int n = properties.maxPassages();
        boolean mcp = protocol == Protocol.MCP;
        var endpoint = mcp
                ? defaultUrl(language)
                : URI.create("https://liberty-wiki-" + language.name().toLowerCase(Locale.ROOT)
                        + ".moltrepublic.ai/api/v1/");
        var server = new WikiServer(
                language,
                protocol,
                mcp,
                endpoint,
                (int) properties.timeout().toSeconds(),
                4 * n,
                n,
                properties.ignoredHeadings());
        return new Connection(0, server, defaultKey(server));
    }

    private URI defaultUrl(Language language) {
        return language == Language.DE ? properties.germanUrl() : properties.englishUrl();
    }

    private String defaultKey(WikiServer server) {
        return server.protocol() == Protocol.MCP && server.endpoint().equals(defaultUrl(server.language()))
                ? properties.apiKey()
                : "";
    }

    private TextEncryptor encryptor() {
        if (encryptionKey.length() < 32) throw new IllegalArgumentException("Token encryption key is missing");
        return Encryptors.delux(encryptionKey, "6d63702d77696b69");
    }

    public Connection preview(WikiServer server, String newKey) {
        var old = connection(server.language(), server.protocol());
        String key = old.server().endpoint().equals(server.endpoint()) ? old.key() : "";
        if (newKey != null && !newKey.isBlank()) key = newKey.strip();
        return new Connection(old.version(), server, key);
    }

    public synchronized void save(long version, WikiServer server, String newKey, String operator) {
        var change = preview(server, newKey);
        if (version != change.version()) throw new ConcurrentModificationException();
        if (server.enabled() && change.key().isBlank()) throw new IllegalArgumentException("Missing key");
        String cipher =
                change.key().equals(defaultKey(server)) ? null : encryptor().encrypt(change.key());
        db.useHandle(h -> h.createUpdate("""
            INSERT OR REPLACE INTO wiki_server
                (language,protocol,version,enabled,endpoint,timeout_seconds,max_hits,max_passages,ignored_headings,
                 encrypted_key,changed_by,changed_at)
            VALUES (:language,:protocol,:version,:enabled,:endpoint,:timeout,:hits,:passages,:headings,:key,:operator,:at)
            """)
                .bind("language", server.language().name())
                .bind("protocol", server.protocol().name())
                .bind("version", version + 1)
                .bind("enabled", server.enabled())
                .bind("endpoint", server.endpoint().toString())
                .bind("timeout", server.timeoutSeconds())
                .bind("hits", server.maxHits())
                .bind("passages", server.maxPassages())
                .bind("headings", String.join("\n", server.ignoredHeadings()))
                .bind("key", cipher)
                .bind("operator", operator)
                .bind("at", Instant.now().toEpochMilli())
                .execute());
    }
}
