package zone.ancap.mechamises.infrastructure.knowledge.adapter.out;

import static org.assertj.core.api.Assertions.*;

import com.sun.net.httpserver.*;
import java.io.IOException;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.json.JsonMapper;
import zone.ancap.mechamises.application.knowledge.service.*;
import zone.ancap.mechamises.domain.knowledge.*;
import zone.ancap.mechamises.domain.knowledge.WikiServer.*;
import zone.ancap.mechamises.infrastructure.config.TestDatabase;
import zone.ancap.mechamises.infrastructure.knowledge.config.WikiProperties;

class RestWikiTest {
    private final Queue<String> replies = new ConcurrentLinkedQueue<>();
    private final List<String> requests = new CopyOnWriteArrayList<>();
    private final List<String> bodies = new CopyOnWriteArrayList<>();
    private HttpServer server;
    private RestWiki wiki;
    private volatile int status = 200;

    @BeforeEach
    void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", this::handle);
        server.start();
        wiki = new RestWiki(
                URI.create("http://127.0.0.1:" + server.getAddress().getPort() + "/api/v1"),
                "test-secret",
                Duration.ofSeconds(3));
    }

    private void handle(HttpExchange exchange) throws IOException {
        try (exchange) {
            requests.add(exchange.getRequestMethod() + " " + exchange.getRequestURI());
            var headers = exchange.getRequestHeaders();
            if (!"Bearer test-secret".equals(headers.getFirst("Authorization")) || headers.containsKey("Origin")) {
                exchange.sendResponseHeaders(401, -1);
                return;
            }
            if (exchange.getRequestMethod().equals("POST")
                    && !"application/json".equals(headers.getFirst("Content-Type"))) {
                exchange.sendResponseHeaders(415, -1);
                return;
            }
            bodies.add(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            var body = Objects.toString(replies.poll(), "{}").getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            if (status == 302) exchange.getResponseHeaders().set("Location", "/unexpected");
            exchange.sendResponseHeaders(status, body.length);
            exchange.getResponseBody().write(body);
        }
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    @Test
    void authenticatesHealthSearchAndOnceEncodedPageReads() {
        replies.add("""
            {"status":{"index_state":"ready"}}""");
        replies.add("""
            {"hits":[{"path":"Öl/A +%#?.md","title":"Öl","heading":"Preis","snippet":"Auszug","score":4.5}],"next_cursor":null}""");
        replies.add("""
            {"path":"Öl/A +%#?.md","content":"# Öl\\n## Preis\\nQuelle"}""");
        var db = TestDatabase.create();
        var journal = new WikiCallLog(db);
        var config = new WikiServer(
                Language.DE, Protocol.REST, true, URI.create("https://wiki.example/api/v1/"), 3, 10, 1, Set.of());
        var recorded = new RecordedWiki(wiki, config, journal);
        var lookup = new FindPassages(recorded, 1, Set.of());
        lookup.checkAvailable();
        assertThat(lookup.matching("Öl")).containsExactly(new Passage("Öl", "Preis", "Quelle"));
        assertThat(requests)
                .containsExactly(
                        "GET /api/v1/health",
                        "POST /api/v1/search",
                        "GET /api/v1/page?path=%C3%96l%2FA%20%2B%25%23%3F.md");
        assertThat(journal.recent(null)).extracting(WikiCallLog.Call::protocol).containsExactly("REST", "REST", "REST");
        assertThat(journal.recent(null).get(1).result()).contains("4.5");
        assertThat(journal.recent(null).toString()).doesNotContain("test-secret");
        assertThatThrownBy(recorded::tools).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void followsNumericCursorWithoutExceedingFiftyOrOverallLimit() {
        String first = String.join(",", Collections.nCopies(50, "{\"path\":\"a.md\",\"title\":\"A\"}"));
        replies.add("{\"hits\":[" + first + "],\"next_cursor\":72}");
        replies.add("""
            {"hits":[{"path":"b.md","title":"B"}],"next_cursor":90}""");
        var hits = wiki.search("+Recht -Staat", 51);
        assertThat(hits).hasSize(51);
        assertThat(hits.getLast().pageTitle()).isEqualTo("B");
        var json = new JsonMapper();
        assertThat(json.readTree(bodies.getFirst())).isEqualTo(json.readTree("""
            {"query":"+Recht -Staat","limit":50}"""));
        assertThat(json.readTree(bodies.getLast())).isEqualTo(json.readTree("""
            {"query":"+Recht -Staat","limit":1,"cursor":72}"""));
        assertThat(requests).hasSize(2);
    }

    @Test
    void rejectsCyclesAndInvalidResponses() {
        var repeated = """
            {"hits":[{"path":"a.md"}],"next_cursor":10}""";
        replies.addAll(List.of(repeated, repeated, "not JSON", "{}", "{\"path\":\"wrong.md\",\"content\":\"wrong\"}"));
        assertThatThrownBy(() -> wiki.search("abc", 5)).isInstanceOf(WikiUnavailableException.class);
        assertThat(requests).hasSize(2);
        assertThatThrownBy(wiki::checkAvailable).isInstanceOf(WikiUnavailableException.class);
        assertThatThrownBy(() -> wiki.search("abc", 5)).isInstanceOf(WikiUnavailableException.class);
        assertThatThrownBy(() -> wiki.page("right.md")).isInstanceOf(WikiUnavailableException.class);
    }

    @ParameterizedTest
    @ValueSource(ints = {302, 400, 401, 403, 404, 408, 429, 500, 503})
    void distinguishesOutagesFromPermanentErrors(int code) {
        status = code;
        replies.add("{\"message\":\"test-secret\"}");
        var journal = new WikiCallLog(TestDatabase.create());
        var settings = new WikiServer(
                Language.EN, Protocol.REST, true, URI.create("https://wiki.example/api/v1/"), 3, 10, 1, Set.of());
        var recorded = new RecordedWiki(wiki, settings, journal);
        var failure = catchThrowable(() -> recorded.search("abc", 10));
        assertThat(journal.recent(null).getFirst().result()).isEqualTo("HTTP " + code);
        assertThat(failure).isInstanceOf(WikiUnavailableException.class).hasMessageNotContaining("test-secret");
        assertThat(((WikiUnavailableException) failure).temporary())
                .isEqualTo(code == 408 || code == 429 || code >= 500);
        assertThat(requests).hasSize(1);
    }

    @Test
    void reportsBuildingIndexWithoutPretendingThereAreNoResults() {
        replies.add("{\"status\":{\"index_building\":true}}");
        assertThatThrownBy(wiki::checkAvailable).isInstanceOf(IndexBuilding.class);
    }

    @Test
    void selectsTheSameLanguageBackupOnlyWhenConfigured() {
        var db = TestDatabase.create();
        var journal = new WikiCallLog(db);
        var config = new WikiProperties(
                URI.create("https://de.example/mcp"),
                URI.create("https://en.example/mcp"),
                "shared",
                Duration.ofSeconds(3),
                2,
                Set.of());
        var servers = new JdbiWikiServers(db, config, "X".repeat(32));
        var rest = new WikiServer(
                Language.DE, Protocol.REST, true, URI.create("https://de.example/api/v1/"), 3, 30, 4, Set.of());
        servers.save(0, rest, "rest-key", "admin");
        var active = RecordedWiki.select(servers, Language.DE, journal);
        assertThat(((RecordedWiki) active.wiki()).remote()).isInstanceOf(RestWiki.class);
        var backup = active.backup().get().orElseThrow();
        assertThat(((RecordedWiki) backup.wiki()).remote()).isInstanceOf(McpWiki.class);
        assertThat(((RecordedWiki) backup.wiki()).server().language()).isEqualTo(Language.DE);
        assertThat(backup.maxPassages()).isEqualTo(2);
        assertThat(RecordedWiki.select(servers, Language.EN, journal).backup().get())
                .isEmpty();
        var disabled = new WikiServer(Language.DE, Protocol.MCP, false, config.germanUrl(), 3, 30, 2, Set.of());
        servers.save(0, disabled, "", "admin");
        assertThat(active.backup().get()).isEmpty();
    }
}
