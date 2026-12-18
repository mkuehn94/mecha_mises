package zone.ancap.mechamises.infrastructure.knowledge.adapter.out;

import static org.assertj.core.api.Assertions.*;

import java.net.URI;
import java.time.*;
import java.util.ConcurrentModificationException;
import java.util.Set;
import org.junit.jupiter.api.Test;
import zone.ancap.mechamises.domain.knowledge.WikiServer;
import zone.ancap.mechamises.domain.knowledge.WikiServer.Language;
import zone.ancap.mechamises.infrastructure.config.TestDatabase;
import zone.ancap.mechamises.infrastructure.knowledge.config.WikiProperties;

class JdbiWikiServersTest {
    @Test
    void neverSendsTheSharedKeyToAChangedEndpoint() {
        var db = TestDatabase.create();
        var props = new WikiProperties(
                URI.create("https://de.example.org/mcp"),
                URI.create("https://en.example.org/mcp"),
                "shared",
                Duration.ofSeconds(5),
                3,
                Set.of("References"));
        var servers = new JdbiWikiServers(db, props, "k".repeat(32));
        var custom = new WikiServer(
                Language.DE,
                WikiServer.Protocol.MCP,
                true,
                URI.create("https://new.example.org/mcp"),
                10,
                20,
                5,
                Set.of("Quellen"));
        assertThat(servers.active(Language.DE).key()).isEqualTo("shared");
        assertThat(servers.preview(custom, "").key()).isEmpty();
        assertThatThrownBy(() -> servers.save(0, custom, "", "me")).isInstanceOf(IllegalArgumentException.class);
        servers.save(0, custom, "other-key", "me");
        assertThat(servers.active(Language.EN).key()).isEqualTo("shared");
        assertThat(servers.active(Language.DE).key()).isEqualTo("other-key");
        assertThat(servers.active(Language.DE).server()).isEqualTo(custom);
        assertThatThrownBy(() -> servers.save(0, custom, "", "me")).isInstanceOf(ConcurrentModificationException.class);
        servers.save(1, custom, "", "me");
        assertThat(servers.active(Language.DE).key()).isEqualTo("other-key");
        String stored = db.withHandle(h -> h.createQuery("SELECT encrypted_key FROM wiki_server")
                .mapTo(String.class)
                .one());
        assertThat(stored).doesNotContain("other-key");
        var rest = servers.connection(Language.DE, WikiServer.Protocol.REST);
        assertThat(rest.server().enabled()).isFalse();
        assertThat(rest.key()).isEmpty();
        var enabled = new WikiServer(
                Language.DE, WikiServer.Protocol.REST, true, rest.server().endpoint(), 5, 80, 2, Set.of());
        servers.save(0, enabled, "rest-secret", "me");
        var restarted = new JdbiWikiServers(db, props, "k".repeat(32));
        assertThat(restarted.active(Language.DE).server()).isEqualTo(enabled);
        assertThat(restarted.active(Language.DE).key()).isEqualTo("rest-secret");
        assertThat(restarted.active(Language.EN).server().protocol()).isEqualTo(WikiServer.Protocol.MCP);
        restarted.save(1, rest.server(), "", "me");
        assertThat(servers.active(Language.DE).key()).isEqualTo("other-key");
        assertThat(servers.active(Language.DE).version()).isEqualTo(2);
        assertThat(servers.connection(Language.DE, WikiServer.Protocol.REST).key())
                .isEqualTo("rest-secret");
    }
}
