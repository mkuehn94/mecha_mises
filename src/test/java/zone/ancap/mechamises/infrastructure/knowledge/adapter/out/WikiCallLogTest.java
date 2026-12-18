package zone.ancap.mechamises.infrastructure.knowledge.adapter.out;

import static org.assertj.core.api.Assertions.*;

import java.net.URI;
import java.time.Duration;
import java.util.Set;
import org.junit.jupiter.api.Test;
import zone.ancap.mechamises.application.knowledge.service.QueryContext;
import zone.ancap.mechamises.application.knowledge.service.WikiUnavailableException;
import zone.ancap.mechamises.domain.knowledge.WikiServer;
import zone.ancap.mechamises.domain.knowledge.WikiServer.Language;
import zone.ancap.mechamises.infrastructure.config.TestDatabase;

class WikiCallLogTest {
    @Test
    void logsTheActualQueryAndRankedResultsWithoutCredentials() throws Exception {
        var journal = new WikiCallLog(TestDatabase.create());
        var settings = new WikiServer(
                Language.DE, WikiServer.Protocol.MCP, true, URI.create("https://wiki.example/mcp"), 5, 5, 1, Set.of());
        try (var server = new FakeMcpServer()) {
            server.replyWith("""
                {"index_building":false,"hits":[{"path":"x.md","title":"Mindestlohn","heading":"","snippet":"Lohn","score":26.2}]}
                """);
            var remote = new McpWiki(server.url(), server.apiKey(), Duration.ofSeconds(5));
            var wiki = new RecordedWiki(remote, settings, journal);
            ScopedValue.where(QueryContext.MENTION, "42")
                    .where(QueryContext.TEST, true)
                    .run(() -> wiki.search("Lohn", 9));
            assertThat(server.onlyToolCall().at("/arguments/limit").asInt()).isEqualTo(5);
            var call = journal.recent("42").getFirst();
            assertThat(call.argument()).isEqualTo("Lohn");
            assertThat(call.hitCount()).isOne();
            assertThat(call.test()).isTrue();
            assertThat(call.result()).contains("26.2", "Mindestlohn");
            server.failWith("private " + server.apiKey());
            assertThatThrownBy(() -> wiki.page("x.md")).isInstanceOf(WikiUnavailableException.class);
            var failed = journal.recent(null).getFirst();
            assertThat(failed.status()).isEqualTo("ERROR");
            assertThat(failed.toString()).doesNotContain(server.apiKey());
        }
    }
}
