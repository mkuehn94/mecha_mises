package zone.ancap.mechamises.infrastructure.inference.adapter.out;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.math.BigDecimal;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import zone.ancap.mechamises.application.inference.service.IncompleteAnswerException;
import zone.ancap.mechamises.application.inference.service.ModelUnavailableException;
import zone.ancap.mechamises.domain.inference.Completion;
import zone.ancap.mechamises.domain.inference.ModelRequest;
import zone.ancap.mechamises.domain.inference.Purpose;
import zone.ancap.mechamises.infrastructure.inference.config.InferenceProperties;

/** The replies in this test were recorded from Surplus Intelligence and shortened. */
@ExtendWith(OutputCaptureExtension.class)
class OpenAiLanguageModelTest {

    private static final ModelRequest REQUEST =
            new ModelRequest(Purpose.REPLY, "some-model", "Answer with one word.", "Capital of Austria?", 200);

    private final List<JsonNode> requests = new CopyOnWriteArrayList<>();
    private final List<String> authorizations = new CopyOnWriteArrayList<>();
    private volatile int status = 200;
    private volatile String body = "";
    private HttpServer server;
    private OpenAiLanguageModel model;

    @BeforeEach
    void startServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/v1/chat/completions", this::handle);
        server.start();
        URI baseUrl = URI.create("http://localhost:" + server.getAddress().getPort() + "/v1");
        model = new OpenAiLanguageModel(
                new InferenceProperties(baseUrl, "test-key", Duration.ofSeconds(5), List.of("google")));
    }

    @AfterEach
    void stopServer() {
        server.stop(0);
    }

    @Test
    void updatesAndClearsProviderRestrictionsBetweenRequests() {
        var blocked = new java.util.concurrent.atomic.AtomicReference<>(List.of("acme"));
        var active = OpenAiLanguageModel.routingFor(URI.create("https://api.surplusintelligence.ai/v1"), blocked::get);
        assertThat(active.get())
                .containsOnlyKeys("providers_blocked")
                .containsEntry("providers_blocked", List.of("acme"));
        blocked.set(List.of());
        assertThat(active.get()).isEmpty();
    }

    @Test
    void doesNotSendRoutingExtensionsToOtherProviders() {
        for (String host :
                List.of("api.venice.ai/api/v1", "api.openai.com/v1", "api.surplusintelligence.ai.example.org/v1")) {
            assertThat(OpenAiLanguageModel.routingFor(URI.create("https://" + host), () -> List.of("google"))
                            .get())
                    .isEmpty();
        }
    }

    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.ValueSource(strings = {"/api/v1", "/gateway/openai/v1"})
    void preservesCustomBasePathsAndSendsOnlyStandardFields(String path) {
        server.createContext(path + "/chat/completions", this::handle);
        model = new OpenAiLanguageModel(new InferenceProperties(
                URI.create("http://localhost:" + server.getAddress().getPort() + path),
                "test-key",
                Duration.ofSeconds(5),
                List.of("google")));
        body = """
            {"id":"chatcmpl-1","object":"chat.completion","created":1797525690,"model":"some-model",
            "choices":[{"index":0,"message":{"role":"assistant","content":"Vienna"},"finish_reason":"stop"}],
            "usage":{"prompt_tokens":12,"completion_tokens":1,"total_tokens":13}}""";
        assertThat(model.complete(REQUEST).text()).isEqualTo("Vienna");
        assertThat(requests)
                .singleElement()
                .satisfies(request -> assertThat(request.propertyNames())
                        .containsExactlyInAnyOrder("model", "messages", "max_tokens"));
    }

    @Test
    void returnsTheAnswerWithItsCost() {
        body = """
                {"id":"chatcmpl-1","object":"chat.completion","created":1797525690,"model":"some-model",
                "choices":[{"index":0,"message":{"role":"assistant","content":"Vienna"},"finish_reason":"stop",
                "logprobs":null}],"usage":{"completion_tokens":54,"prompt_tokens":80,"total_tokens":134,
                "buyer_cost_micro":22,"cost":0.000022}}""";

        assertThat(model.complete(REQUEST)).isEqualTo(new Completion("Vienna", 80, 54, new BigDecimal("0.000022")));
        assertThat(authorizations).containsExactly("Bearer test-key");
        assertThat(requests).singleElement().satisfies(request -> {
            assertThat(request.get("model").asString()).isEqualTo("some-model");
            assertThat(request.get("max_tokens").asInt()).isEqualTo(200);
            assertThat(request.has("providers_blocked")).isFalse();
            assertThat(request.at("/messages/0/role").asString()).isEqualTo("system");
            assertThat(request.at("/messages/0/content").asString()).isEqualTo("Answer with one word.");
            assertThat(request.at("/messages/1/role").asString()).isEqualTo("user");
            assertThat(request.at("/messages/1/content").asString()).isEqualTo("Capital of Austria?");
        });
    }

    @Test
    void warnsOnlyWhenTheServiceDoesNotSayWhatACallCost(CapturedOutput output) {
        String answer = """
                {"id":"chatcmpl-1","object":"chat.completion","created":1797525690,"model":"some-model",
                "choices":[{"index":0,"message":{"role":"assistant","content":"Vienna"},"finish_reason":"stop",
                "logprobs":null}],"usage":{"completion_tokens":54,"prompt_tokens":80,"total_tokens":134%s}}""";

        body = answer.formatted(",\"cost\":0");
        model.complete(REQUEST);
        assertThat(output).doesNotContain("WARN");

        body = answer.formatted("");
        model.complete(REQUEST);
        assertThat(output).contains("WARN", "budget");
    }

    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.CsvSource({
        "400,parameters",
        "401,API key",
        "402,credit",
        "403,permissions",
        "404,model ID",
        "422,parameters",
        "429,quota",
        "503,Provider"
    })
    void reportsOnlySafeStatusAndGuidance(int code, String hint, CapturedOutput output) {
        status = code;
        body = """
                {"error":{"type":"server_error","message":"private response containing a secret"}}""";
        assertThatThrownBy(() -> model.complete(REQUEST))
                .isInstanceOf(ModelUnavailableException.class)
                .hasMessageContaining("HTTP " + code)
                .hasMessageContaining(hint)
                .hasMessageNotContaining("secret")
                .hasNoCause();
        assertThat(output).doesNotContain("private response");
        assertThat(requests).hasSize(1);
    }

    @Test
    void reportsAnErrorThatIsDisguisedAsSuccess() {
        body = """
                {"error":{"type":"server_error","message":"upstream_generation_timeout"}}""";

        assertUnavailable();
    }

    /** Recorded on 2026-12-17: the provider broke off while the model was still thinking. */
    @Test
    void reportsAndLogsAnAnswerThatBreaksOff(CapturedOutput output) {
        body = """
                {"id":"chatcmpl-1","object":"chat.completion","created":1797533391,"model":"some-model",
                "choices":[{"index":0,"message":{"role":"assistant","content":"","reasoning":"*   User post"},
                "finish_reason":null,"logprobs":null}],"usage":{"prompt_tokens":1012,"completion_tokens":15,
                "total_tokens":1027,"cost":0.000003},"surplus":{"provider":"google"}}""";

        assertIncomplete("0.000003");
        assertThat(output).contains("WARN").doesNotContain("google", "User post");
    }

    @Test
    void reportsAnAnswerThatReachedTheLengthLimit() {
        body = """
                {"id":"chatcmpl-1","object":"chat.completion","created":1797533391,"model":"some-model",
                "choices":[{"index":0,"message":{"role":"assistant","content":"Vien"},"finish_reason":"length",
                "logprobs":null}],"usage":{"prompt_tokens":80,"completion_tokens":200,"total_tokens":280,
                "cost":0.0004}}""";

        assertIncomplete("0.0004");
    }

    private void assertIncomplete(String cost) {
        assertThatThrownBy(() -> model.complete(REQUEST))
                .isInstanceOfSatisfying(
                        IncompleteAnswerException.class,
                        e -> assertThat(e.costInUsd()).isEqualByComparingTo(cost));
        assertThat(requests).hasSize(1);
    }

    private void assertUnavailable() {
        assertThatThrownBy(() -> model.complete(REQUEST)).isInstanceOf(ModelUnavailableException.class);
    }

    private void handle(HttpExchange exchange) throws IOException {
        try (exchange) {
            authorizations.add(exchange.getRequestHeaders().getFirst("Authorization"));
            requests.add(new JsonMapper().readTree(exchange.getRequestBody().readAllBytes()));
            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(status, bytes.length);
            exchange.getResponseBody().write(bytes);
        }
    }
}
