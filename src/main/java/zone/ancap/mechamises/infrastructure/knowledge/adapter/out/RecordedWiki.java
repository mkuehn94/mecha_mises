package zone.ancap.mechamises.infrastructure.knowledge.adapter.out;

import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;
import zone.ancap.mechamises.application.knowledge.port.out.Wiki;
import zone.ancap.mechamises.application.knowledge.service.FindPassages;
import zone.ancap.mechamises.application.knowledge.service.WikiUnavailableException;
import zone.ancap.mechamises.domain.knowledge.*;
import zone.ancap.mechamises.domain.knowledge.WikiServer.Protocol;

public record RecordedWiki(Wiki remote, WikiServer server, WikiCallLog journal) implements Wiki {
    public static FindPassages.Selection select(
            JdbiWikiServers servers, WikiServer.Language language, WikiCallLog journal) {
        var connection = servers.active(language);
        var server = connection.server();
        if (!server.enabled()) throw new WikiUnavailableException("Wiki disabled");
        return new FindPassages.Selection(
                connect(connection, journal),
                server.maxPassages(),
                server.ignoredHeadings(),
                () -> backup(servers, server, journal));
    }

    private static Optional<FindPassages.Selection> backup(
            JdbiWikiServers servers, WikiServer primary, WikiCallLog journal) {
        if (primary.protocol() != Protocol.REST) return Optional.empty();
        var connection = servers.connection(primary.language(), Protocol.MCP);
        var server = connection.server();
        if (!server.enabled() || connection.key().isBlank()) return Optional.empty();
        return Optional.of(new FindPassages.Selection(
                connect(connection, journal), server.maxPassages(), server.ignoredHeadings()));
    }

    public static RecordedWiki connect(JdbiWikiServers.Connection connection, WikiCallLog journal) {
        var server = connection.server();
        if (connection.key().isBlank()) throw new WikiUnavailableException("No key configured");
        var timeout = Duration.ofSeconds(server.timeoutSeconds());
        Wiki wiki = switch (server.protocol()) {
            case MCP -> new McpWiki(server.endpoint(), connection.key(), timeout);
            case REST -> new RestWiki(server.endpoint(), connection.key(), timeout);
        };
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
        if (!(remote instanceof McpWiki mcp)) throw new IllegalArgumentException("Only MCP supports tool discovery");
        return perform("tools/list", "", null, mcp::tools);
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
        } catch (WikiHttpError failure) {
            journal.finish(id, "ERROR", null, failure.getMessage());
            throw failure;
        } catch (RuntimeException unavailable) {
            String status = unavailable instanceof IndexBuilding ? "INDEXING" : "ERROR";
            journal.finish(id, status, null, null);
            String detail = "Wiki " + server.language() + " " + server.protocol() + " " + tool + " " + status;
            if (unavailable instanceof WikiUnavailableException.Temporary || unavailable instanceof IndexBuilding)
                throw new WikiUnavailableException.Temporary(detail);
            throw new WikiUnavailableException(detail);
        }
    }

    private static String summary(Object answer) {
        if (answer instanceof List<?> list)
            return list.stream().map(Object::toString).collect(java.util.stream.Collectors.joining("\n"));
        return "";
    }
}
