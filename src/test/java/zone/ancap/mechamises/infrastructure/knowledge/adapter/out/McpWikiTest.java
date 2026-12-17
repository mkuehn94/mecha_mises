package zone.ancap.mechamises.infrastructure.knowledge.adapter.out;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.time.Duration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import zone.ancap.mechamises.application.knowledge.service.WikiUnavailableException;
import zone.ancap.mechamises.domain.knowledge.SearchHit;
import zone.ancap.mechamises.domain.knowledge.WikiPage;

class McpWikiTest {

    private static final Duration TIMEOUT = Duration.ofSeconds(5);

    private FakeMcpServer server;
    private McpWiki wiki;

    @BeforeEach
    void startServer() throws IOException {
        server = new FakeMcpServer();
        wiki = new McpWiki(server.url(), server.apiKey(), TIMEOUT);
    }

    @AfterEach
    void stopServer() {
        server.close();
    }

    @Test
    void searchesTheWiki() {
        server.replyWith("""
                {"reply":"wiki_search","hits":[{"path":"begriffe/mindestlohn.md","title":"Mindestlohn",\
                "type":"concept","heading":"Kernidee","snippet":"Ein Mindestpreis für Arbeit…","score":26.2}],\
                "next_cursor":null,"index_building":false}""");

        assertThat(wiki.search("Mindestlohn", 3))
                .containsExactly(new SearchHit(
                        "begriffe/mindestlohn.md", "Mindestlohn", "Kernidee", "Ein Mindestpreis für Arbeit…", 26.2));
        assertThat(server.onlyToolCall().get("name").asString()).isEqualTo("wiki_search");
        assertThat(server.onlyToolCall().at("/arguments/query").asString()).isEqualTo("Mindestlohn");
        assertThat(server.onlyToolCall().at("/arguments/limit").asInt()).isEqualTo(3);
    }

    @Test
    void readsAPage() {
        server.replyWith("""
                {"reply":"wiki_document","path":"begriffe/mindestlohn.md","content":"# Mindestlohn\\n\\nText."}""");

        assertThat(wiki.page("begriffe/mindestlohn.md")).isEqualTo(new WikiPage("# Mindestlohn\n\nText."));
        assertThat(server.onlyToolCall().get("name").asString()).isEqualTo("wiki_get");
        assertThat(server.onlyToolCall().at("/arguments/path").asString()).isEqualTo("begriffe/mindestlohn.md");
    }

    @Test
    void findsNothing() {
        server.replyWith("""
                {"reply":"wiki_search","hits":[],"next_cursor":null,"index_building":false}""");

        assertThat(wiki.search("qqzzxxy", 3)).isEmpty();
    }

    @Test
    void doesNotMistakeAnUnfinishedIndexForNoHits() {
        server.replyWith("""
                {"reply":"wiki_search","hits":[],"next_cursor":null,"index_building":true}""");

        assertUnavailable(wiki);
    }

    @Test
    void reportsAFailedTool() {
        server.failWith("internal error");

        assertUnavailable(wiki);
    }

    @Test
    void reportsAnAnswerItCannotRead() {
        server.replyWith("not json");

        assertUnavailable(wiki);
    }

    @Test
    void reportsAWrongKey() {
        assertUnavailable(new McpWiki(server.url(), "wrong-key", TIMEOUT));
    }

    @Test
    void checksWhetherTheWikiIsThereWithoutSearching() {
        assertThatCode(wiki::checkAvailable).doesNotThrowAnyException();

        server.close();
        assertThatThrownBy(wiki::checkAvailable).isInstanceOf(WikiUnavailableException.class);
    }

    @Test
    void reportsAWikiThatIsDown() {
        server.close();
        assertUnavailable(wiki);
    }

    private static void assertUnavailable(McpWiki wiki) {
        assertThatThrownBy(() -> wiki.search("wage", 3)).isInstanceOf(WikiUnavailableException.class);
    }
}
