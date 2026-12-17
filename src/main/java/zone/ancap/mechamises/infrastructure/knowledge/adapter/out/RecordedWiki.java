package zone.ancap.mechamises.infrastructure.knowledge.adapter.out;

import java.time.Duration;
import java.util.List;
import java.util.function.Supplier;
import zone.ancap.mechamises.application.knowledge.port.out.Wiki;
import zone.ancap.mechamises.application.knowledge.service.FindPassages;
import zone.ancap.mechamises.application.knowledge.service.WikiUnavailableException;
import zone.ancap.mechamises.domain.knowledge.*;

public record RecordedWiki(McpWiki remote, WikiServer server, WikiCallLog journal) implements Wiki {
    public static FindPassages.Selection select(JdbiWikiServers.Connection connection, WikiCallLog journal) {
        var server = connection.server();
        if (!server.enabled()) throw new WikiUnavailableException("Wiki disabled");
        return new FindPassages.Selection(connect(connection, journal), server.maxPassages(), server.ignoredHeadings());
    }

    public static RecordedWiki connect(JdbiWikiServers.Connection connection, WikiCallLog journal) {
        var server = connection.server();
        if (connection.key().isBlank()) throw new WikiUnavailableException("No key configured");
        var wiki = new McpWiki(server.endpoint(), connection.key(), Duration.ofSeconds(server.timeoutSeconds()));
        return new RecordedWiki(wiki, server, journal);
    }

    @Override
    public void checkAvailable() {
        perform("ping", "", null, () -> {
            remote.checkAvailable();
            return "";
        });
    }

    public List<String> tools() {
        return perform("tools/list", "", null, remote::tools);
    }

    @Override
    public List<SearchHit> search(String query, int maxHits) {
        int limit = server.maxHits();
        return perform("wiki_search", query, limit, () -> remote.search(query, limit));
    }

    @Override
    public WikiPage page(String path) {
        return perform("wiki_get", path, null, () -> remote.page(path));
    }

    private <T> T perform(String tool, String argument, Integer maxHits, Supplier<T> request) {
        long id = journal.start(server, tool, argument, maxHits);
        try {
            T answer = request.get();
            Integer count = answer instanceof List<?> list ? list.size() : null;
            journal.finish(id, "OK", count, summary(answer));
            return answer;
        } catch (RuntimeException unavailable) {
            String status = unavailable instanceof McpWiki.IndexBuilding ? "INDEXING" : "ERROR";
            journal.finish(id, status, null, null);
            throw new WikiUnavailableException("Wiki " + server.language() + " " + tool + " " + status);
        }
    }

    private static String summary(Object answer) {
        if (answer instanceof List<?> list)
            return list.stream().map(Object::toString).collect(java.util.stream.Collectors.joining("\n"));
        return "";
    }
}
