package zone.ancap.mechamises.infrastructure.xaccount.adapter.out;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import zone.ancap.mechamises.application.xaccount.service.XRefusedException;
import zone.ancap.mechamises.application.xaccount.service.XUnavailableException;
import zone.ancap.mechamises.domain.xaccount.SignInAttempt;
import zone.ancap.mechamises.domain.xaccount.XAccount;
import zone.ancap.mechamises.domain.xaccount.XTokens;
import zone.ancap.mechamises.infrastructure.xaccount.config.XProperties;

class XdkSignInTest {

    private static final Instant NOW = Instant.parse("2026-12-17T10:00:00Z");
    private static final XTokens TOKENS = new XTokens("access", "refresh", NOW);

    private final List<String> requests = new ArrayList<>();
    private HttpServer server;
    private int status = 200;
    private String body = "";
    private XdkSignIn signIn;

    @BeforeEach
    void startServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/", this::handle);
        server.start();
        URI apiUrl = URI.create("http://localhost:" + server.getAddress().getPort());
        var properties = new XProperties(
                "client", "secret", "k".repeat(64), URI.create("https://bot.example/x/callback"), apiUrl);
        signIn = new XdkSignIn(properties, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @AfterEach
    void stopServer() {
        server.stop(0);
    }

    @Test
    void sendsTheOperatorToXWithTheRightRequest() {
        SignInAttempt attempt = signIn.begin();

        assertThat(attempt.url().toString())
                .startsWith("https://x.com/i/oauth2/authorize?")
                .contains(
                        "client_id=client",
                        "redirect_uri=https%3A%2F%2Fbot.example%2Fx%2Fcallback",
                        "scope=tweet.read+tweet.write+users.read+offline.access",
                        "state=" + attempt.state(),
                        "code_challenge_method=S256")
                .doesNotContain(attempt.codeVerifier(), "secret");
        assertThat(attempt.state())
                .hasSizeGreaterThanOrEqualTo(43)
                .isNotEqualTo(signIn.begin().state());
    }

    @Test
    void redeemsTheCode() {
        body = """
                {"token_type":"bearer","expires_in":7200,"access_token":"a1","refresh_token":"r1",
                "scope":"users.read tweet.read tweet.write offline.access"}""";

        assertThat(signIn.redeem("the-code", "the-verifier")).isEqualTo(new XTokens("a1", "r1", NOW.plusSeconds(7200)));
        assertThat(requests.getFirst())
                .startsWith("POST /2/oauth2/token Basic Y2xpZW50OnNlY3JldA==")
                .contains("grant_type=authorization_code", "code=the-code", "code_verifier=the-verifier");
    }

    @Test
    void renewsTokens() {
        body = """
                {"token_type":"bearer","expires_in":7200,"access_token":"a2","refresh_token":"r2"}""";

        assertThat(signIn.renew("r1")).isEqualTo(new XTokens("a2", "r2", NOW.plusSeconds(7200)));
        assertThat(requests.getFirst()).contains("grant_type=refresh_token", "refresh_token=r1");
    }

    @Test
    void keepsTheRefreshTokenIfXSendsNoNewOne() {
        body = """
                {"token_type":"bearer","expires_in":7200,"access_token":"a2"}""";

        assertThat(signIn.renew("r1").refreshToken()).isEqualTo("r1");
    }

    @Test
    void asksWhichAccountSignedIn() {
        body = """
                {"data":{"id":"42","name":"Mecha Mises","username":"mecha_mises"}}""";

        assertThat(signIn.accountOf(TOKENS)).isEqualTo(new XAccount("42", "mecha_mises"));
        assertThat(requests.getFirst()).startsWith("GET /2/users/me Bearer access");
    }

    @Test
    void tellsARefusalFromAnOutage() {
        status = 400;
        assertThatThrownBy(() -> signIn.renew("r1")).isInstanceOf(XRefusedException.class);
        status = 402;
        assertThatThrownBy(() -> signIn.accountOf(TOKENS)).isInstanceOf(XRefusedException.class);
        status = 429;
        assertThatThrownBy(() -> signIn.renew("r1")).isInstanceOf(XUnavailableException.class);
        status = 503;
        assertThatThrownBy(() -> signIn.accountOf(TOKENS)).isInstanceOf(XUnavailableException.class);
        assertThat(requests).hasSize(4);
    }

    @Test
    void reportsThatXCannotBeReached() {
        server.stop(0);

        assertThatThrownBy(() -> signIn.renew("r1")).isInstanceOf(XUnavailableException.class);
    }

    private void handle(HttpExchange exchange) throws IOException {
        try (exchange) {
            requests.add("%s %s %s %s"
                    .formatted(
                            exchange.getRequestMethod(),
                            exchange.getRequestURI(),
                            exchange.getRequestHeaders().getFirst("Authorization"),
                            new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8)));
            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(status, bytes.length == 0 ? -1 : bytes.length);
            exchange.getResponseBody().write(bytes);
        }
    }
}
