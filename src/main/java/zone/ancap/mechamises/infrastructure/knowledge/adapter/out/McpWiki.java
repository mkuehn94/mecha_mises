package zone.ancap.mechamises.infrastructure.knowledge.adapter.out;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.modelcontextprotocol.client.McpClient;
import io.modelcontextprotocol.client.McpSyncClient;
import io.modelcontextprotocol.client.transport.HttpClientStreamableHttpTransport;
import io.modelcontextprotocol.spec.McpSchema.CallToolRequest;
import io.modelcontextprotocol.spec.McpSchema.CallToolResult;
import io.modelcontextprotocol.spec.McpSchema.TextContent;
import java.net.URI;
import java.net.http.HttpRequest;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import tools.jackson.databind.json.JsonMapper;
import zone.ancap.mechamises.application.knowledge.port.out.Wiki;
import zone.ancap.mechamises.application.knowledge.service.WikiUnavailableException;
import zone.ancap.mechamises.domain.knowledge.SearchHit;
import zone.ancap.mechamises.domain.knowledge.WikiPage;

/**
 * Reaches a wiki over MCP.
 *
 * <p>Every call opens its own connection. That costs a moment, but after an outage there is no broken one to repair.
 */
public class McpWiki implements Wiki {

    private static final JsonMapper JSON = new JsonMapper();

    private final URI url;
    private final String apiKey;
    private final Duration timeout;

    public McpWiki(URI url, String apiKey, Duration timeout) {
        this.url = url;
        this.apiKey = apiKey;
        this.timeout = timeout;
    }

    @Override
    public void checkAvailable() {
        try (McpSyncClient client = connect()) {
            client.ping();
        } catch (RuntimeException e) {
            throw new WikiUnavailableException("The wiki did not answer at " + url, e);
        }
    }

    static final class IndexBuilding extends WikiUnavailableException {
        IndexBuilding() {
            super("The wiki is still building its search index");
        }
    }

    List<String> tools() {
        try (McpSyncClient client = connect()) {
            return client.listTools().tools().stream().map(tool -> tool.name()).toList();
        }
    }

    @Override
    public List<SearchHit> search(String searchTerms, int maxHits) {
        SearchReply reply = call("wiki_search", Map.of("query", searchTerms, "limit", maxHits), SearchReply.class);
        if (reply.hits().isEmpty() && reply.indexBuilding()) {
            throw new IndexBuilding();
        }
        return reply.hits().stream().map(Hit::toSearchHit).toList();
    }

    @Override
    public WikiPage page(String path) {
        return new WikiPage(
                call("wiki_get", Map.of("path", path), PageReply.class).content());
    }

    private <T> T call(String tool, Map<String, Object> arguments, Class<T> replyType) {
        try (McpSyncClient client = connect()) {
            CallToolResult result = client.callTool(new CallToolRequest(tool, arguments));
            String text = textOf(result);
            if (Boolean.TRUE.equals(result.isError())) {
                throw new WikiUnavailableException("The wiki failed to run " + tool + ": " + text);
            }
            return JSON.readValue(text, replyType);
        } catch (WikiUnavailableException e) {
            throw e;
        } catch (RuntimeException e) {
            // The MCP client reports network, protocol and login problems as various unchecked exceptions.
            throw new WikiUnavailableException("The wiki did not answer " + tool + " at " + url, e);
        }
    }

    private McpSyncClient connect() {
        var transport = HttpClientStreamableHttpTransport.builder(
                        url.resolve("/").toString())
                .endpoint(url.getPath())
                .requestBuilder(HttpRequest.newBuilder().header("Authorization", "Bearer " + apiKey))
                .connectTimeout(timeout)
                .build();
        return McpClient.sync(transport)
                .initializationTimeout(timeout)
                .requestTimeout(timeout)
                .build();
    }

    private static String textOf(CallToolResult result) {
        return result.content().stream()
                .filter(TextContent.class::isInstance)
                .map(content -> ((TextContent) content).text())
                .findFirst()
                .orElseThrow(() -> new WikiUnavailableException("The wiki sent an empty reply"));
    }

    private record SearchReply(
            List<Hit> hits, @JsonProperty("index_building") boolean indexBuilding) {}

    private record Hit(String path, String title, String heading, String snippet, Double score) {

        private SearchHit toSearchHit() {
            return new SearchHit(path, title, heading, snippet, score);
        }
    }

    private record PageReply(String content) {}
}
