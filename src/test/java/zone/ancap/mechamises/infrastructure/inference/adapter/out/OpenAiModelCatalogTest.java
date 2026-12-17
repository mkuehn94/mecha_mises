package zone.ancap.mechamises.infrastructure.inference.adapter.out;

import static org.assertj.core.api.Assertions.*;

import com.sun.net.httpserver.HttpServer;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.*;
import zone.ancap.mechamises.application.inference.service.ModelUnavailableException;
import zone.ancap.mechamises.infrastructure.inference.config.InferenceProperties;

class OpenAiModelCatalogTest {
    private HttpServer server;
    private OpenAiModelCatalog catalog;
    private volatile String response;
    private volatile String auth;

    @BeforeEach
    void start() throws Exception {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/v1/models", exchange -> {
            try (exchange) {
                auth = exchange.getRequestHeaders().getFirst("Authorization");
                byte[] body = response.getBytes(StandardCharsets.UTF_8);
                exchange.sendResponseHeaders(response.isEmpty() ? 503 : 200, body.length);
                exchange.getResponseBody().write(body);
            }
        });
        server.start();
        URI base = URI.create("http://localhost:" + server.getAddress().getPort() + "/v1/");
        catalog = new OpenAiModelCatalog(new InferenceProperties(base, "test-key", Duration.ofSeconds(2), List.of()));
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    @Test
    void asksTheProviderEveryTimeAndReturnsDistinctIds() {
        response = """
            {"data":[{"id":"z"},{"id":"a"},{"id":"z"}]}
            """;
        assertThat(catalog.fetch()).containsExactly("a", "z");
        assertThat(auth).isEqualTo("Bearer test-key");
        response = "{\"data\":[]}";
        assertThat(catalog.fetch()).isEmpty();
    }

    @Test
    void outagesAndBrokenResponsesAreNotEmptyLists() {
        for (String body : List.of("", "invalid", "{}", "{\"data\":[{}]}")) {
            response = body;
            assertThatThrownBy(catalog::fetch).isInstanceOf(ModelUnavailableException.class);
        }
    }
}
