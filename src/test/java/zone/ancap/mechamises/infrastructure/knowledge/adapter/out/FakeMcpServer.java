package zone.ancap.mechamises.infrastructure.knowledge.adapter.out;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Speaks just enough MCP to answer like the real wiki. The replies in the tests were recorded from it. */
class FakeMcpServer implements AutoCloseable {

    private static final JsonMapper JSON = new JsonMapper();
    private static final String API_KEY = "test-key";

    private final HttpServer server;
    private final List<JsonNode> toolCalls = new CopyOnWriteArrayList<>();
    private volatile String toolReply = "{}";
    private volatile boolean toolFails;

    FakeMcpServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/mcp", this::handle);
        server.start();
    }

    URI url() {
        return URI.create("http://localhost:" + server.getAddress().getPort() + "/mcp");
    }

    String apiKey() {
        return API_KEY;
    }

    void replyWith(String text) {
        toolReply = text;
        toolFails = false;
    }

    void failWith(String text) {
        toolReply = text;
        toolFails = true;
    }

    JsonNode onlyToolCall() {
        if (toolCalls.size() != 1) {
            throw new AssertionError("Expected one tool call but got " + toolCalls);
        }
        return toolCalls.getFirst();
    }

    private void handle(HttpExchange exchange) throws IOException {
        try (exchange) {
            if (!("Bearer " + API_KEY).equals(exchange.getRequestHeaders().getFirst("Authorization"))) {
                exchange.sendResponseHeaders(401, -1);
            } else if (!exchange.getRequestMethod().equals("POST")) {
                exchange.sendResponseHeaders(405, -1);
            } else {
                answer(exchange, JSON.readTree(exchange.getRequestBody().readAllBytes()));
            }
        }
    }

    private void answer(HttpExchange exchange, JsonNode request) throws IOException {
        if (!request.has("id")) {
            exchange.sendResponseHeaders(202, -1);
            return;
        }
        Object result = switch (request.get("method").asString()) {
            case "initialize" ->
                Map.of(
                        "protocolVersion", "2025-06-18",
                        "capabilities", Map.of("tools", Map.of("listChanged", false)),
                        "serverInfo", Map.of("name", "lexikant", "version", "0.1.0-SNAPSHOT"));
            case "tools/call" -> {
                toolCalls.add(request.get("params"));
                yield Map.of("content", List.of(Map.of("type", "text", "text", toolReply)), "isError", toolFails);
            }
            default -> Map.of();
        };
        byte[] body = JSON.writeValueAsString(Map.of("jsonrpc", "2.0", "id", request.get("id"), "result", result))
                .getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "application/json;charset=utf-8");
        exchange.sendResponseHeaders(200, body.length);
        exchange.getResponseBody().write(body);
    }

    @Override
    public void close() {
        server.stop(0);
    }
}
