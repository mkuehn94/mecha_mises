package zone.ancap.mechamises.infrastructure.knowledge.adapter.out;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import zone.ancap.mechamises.application.knowledge.port.out.Wiki;
import zone.ancap.mechamises.application.knowledge.service.WikiUnavailableException;
import zone.ancap.mechamises.domain.knowledge.SearchHit;
import zone.ancap.mechamises.domain.knowledge.WikiPage;

/** MoltRepublic's read-only REST API. Never follow redirects with a wiki credential. */
final class RestWiki implements Wiki {
    private static final HttpClient CLIENT = HttpClient.newHttpClient();
    private static final JsonMapper JSON = new JsonMapper();
    private final URI base;
    private final String key;
    private final Duration timeout;

    RestWiki(URI endpoint, String key, Duration timeout) {
        this.base = URI.create(endpoint.toString().replaceFirst("/+$", "") + "/");
        this.key = key;
        this.timeout = timeout;
    }

    @Override
    public void checkAvailable() {
        var status = send(request("health")).path("status");
        if (!status.isObject()) throw malformed();
        String state = status.path("index_state").asString(status.path("state").asString(""));
        if (status.path("index_building").asBoolean(false) || state.equalsIgnoreCase("building"))
            throw new IndexBuilding();
        if (status.path("index_failed").asBoolean(false) || state.equalsIgnoreCase("failed"))
            throw new WikiUnavailableException.Temporary("Wiki index failed");
    }

    @Override
    public List<SearchHit> search(String query, int maxHits) {
        List<SearchHit> hits = new ArrayList<>();
        Set<Integer> cursors = new HashSet<>();
        Integer cursor = null;
        do {
            int limit = Math.min(50, maxHits - hits.size());
            var reply = searchPage(query, limit, cursor);
            var batch = checkedHits(reply, limit);
            for (var hit : batch) hits.add(toHit(hit));
            cursor = next(reply.path("next_cursor"), cursors);
            if (batch.isEmpty() && cursor != null) throw malformed();
        } while (cursor != null && hits.size() < maxHits);
        return List.copyOf(hits);
    }

    private static JsonNode checkedHits(JsonNode reply, int limit) {
        var batch = reply.path("hits");
        if (!batch.isArray() || batch.size() > limit) throw malformed();
        if (batch.isEmpty() && reply.path("index_building").asBoolean(false)) throw new IndexBuilding();
        return batch;
    }

    private JsonNode searchPage(String query, int limit, Integer cursor) {
        var params = JSON.createObjectNode().put("query", query).put("limit", limit);
        if (cursor != null) params.put("cursor", cursor.intValue());
        return send(request("search")
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(JSON.writeValueAsString(params))));
    }

    private static Integer next(JsonNode node, Set<Integer> seen) {
        if (node.isMissingNode() || node.isNull()) return null;
        if (!node.isIntegralNumber() || !node.canConvertToInt()) throw malformed();
        int cursor = node.asInt();
        if (cursor < 0 || cursor > 10000 || !seen.add(cursor)) throw malformed();
        return cursor;
    }

    private static SearchHit toHit(JsonNode hit) {
        String path = text(hit, "path");
        var score = hit.path("score");
        return new SearchHit(
                path,
                hit.path("title").asString(path),
                hit.path("heading").asString(""),
                hit.path("snippet").asString(""),
                score.isNumber() ? score.asDouble() : null);
    }

    @Override
    public WikiPage page(String path) {
        var encoded = URLEncoder.encode(path, StandardCharsets.UTF_8).replace("+", "%20");
        var reply = send(request("page?path=" + encoded));
        if (reply.has("path") && !path.equals(text(reply, "path"))) throw malformed();
        return new WikiPage(text(reply, "content"));
    }

    private HttpRequest.Builder request(String relative) {
        return HttpRequest.newBuilder(base.resolve(relative))
                .timeout(timeout)
                .header("Accept", "application/json")
                .header("Authorization", "Bearer " + key);
    }

    private static JsonNode send(HttpRequest.Builder request) {
        try {
            var response = CLIENT.send(request.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            int code = response.statusCode();
            if (code >= 500 || code == 408 || code == 429)
                throw new WikiUnavailableException.Temporary("Wiki HTTP " + code);
            if (code != 200) throw new WikiUnavailableException("Wiki HTTP " + code);
            return JSON.readTree(response.body());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new WikiUnavailableException("Interrupted wiki request");
        } catch (IOException e) {
            throw new WikiUnavailableException.Temporary("Wiki connection failed");
        } catch (JacksonException e) {
            throw malformed();
        }
    }

    private static String text(JsonNode object, String name) {
        var value = object.path(name);
        if (!value.isString() || value.asString().isBlank()) throw malformed();
        return value.asString();
    }

    private static WikiUnavailableException malformed() {
        return new WikiUnavailableException("Invalid REST wiki response");
    }
}
