package zone.ancap.mechamises.infrastructure.answering.adapter.out;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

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
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import zone.ancap.mechamises.application.answering.service.PostingRefusedException;
import zone.ancap.mechamises.application.answering.service.ServiceUnavailableException;
import zone.ancap.mechamises.application.xaccount.port.out.Connections;
import zone.ancap.mechamises.application.xaccount.service.CurrentAccess;
import zone.ancap.mechamises.domain.answering.PostId;
import zone.ancap.mechamises.domain.answering.Reply;
import zone.ancap.mechamises.domain.answering.ReplyText;
import zone.ancap.mechamises.domain.audit.Category;
import zone.ancap.mechamises.domain.xaccount.XAccount;
import zone.ancap.mechamises.infrastructure.audit.adapter.out.JdbiExpenses;
import zone.ancap.mechamises.infrastructure.config.TestDatabase;

class XRepliesTest {

    private static final Instant NOW = Instant.parse("2026-12-17T10:00:00Z");
    private static final PostId MENTION = new PostId("1001");
    private static final ReplyText TEXT = new ReplyText("Größe \"zählt\".");

    private final List<String> requests = new ArrayList<>();
    private final JdbiExpenses expenses = new JdbiExpenses(TestDatabase.create());
    private HttpServer server;
    private int status = 201;
    private String body = "{}";
    private XReplies replies;
    private final org.jdbi.v3.core.Jdbi db = TestDatabase.create();

    @BeforeEach
    void startServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/", this::handle);
        server.start();
        Connections connections = mock();
        CurrentAccess access = mock();
        when(connections.account()).thenReturn(Optional.of(new XAccount("77", "mecha_mises")));
        when(access.token()).thenReturn("access");
        replies = new XReplies(
                new XAccess(URI.create("http://localhost:" + server.getAddress().getPort()), connections, access),
                ReservationsTest.forTest(expenses),
                expenses,
                Clock.fixed(NOW, ZoneOffset.UTC),
                db,
                () -> true,
                new JdbiOperations(
                        TestDatabase.create(), true, java.time.Duration.ofSeconds(60), java.time.Duration.ofHours(1)));
    }

    @AfterEach
    void stopServer() {
        server.stop(0);
    }

    @Test
    void resumesWithTheOriginalPageSizeAfterConfigurationChanges() {
        status = 200;
        body = "{}";
        db.useHandle(
                h -> h.execute(
                        "INSERT INTO reply_check (x_account_id,mention_id,next_token,page_size) VALUES('77','1001','next',12)"));
        new JdbiReplyChecks(db)
                .save(new zone.ancap.mechamises.domain.answering.CheckPolicy("", 0, true, 0, 20, 3, 7), "admin");
        assertThat(replies.findReplyTo(MENTION, TEXT)).isEmpty();
        assertThat(replies.findReplyTo(MENTION, TEXT)).isEmpty();
        assertThat(requests.getFirst()).contains("pagination_token=next", "max_results=12");
        assertThat(requests.getLast()).contains("max_results=7");
    }

    @Test
    void repliesToTheMentionAndRecordsTheCost() {
        body = """
                {"data":{"id":"2002","text":"Größe"}}""";

        assertThat(replies.publish(MENTION, TEXT)).isEqualTo(new Reply(new PostId("2002"), NOW));

        assertThat(requests)
                .singleElement()
                .asString()
                .startsWith("POST /2/tweets ")
                .contains("\"in_reply_to_tweet_id\":\"1001\"", "Größe \\\"zählt\\\".");
        assertThat(expenses.spentByCategorySince(NOW).get(Category.X_REPLIES)).isEqualByComparingTo("0.01");
    }

    @Test
    void passesOnWhyXRefused() {
        status = 403;
        body = """
                {"title":"Forbidden","detail":"You are not allowed to reply to this post."}""";

        assertThatThrownBy(() -> replies.publish(MENTION, TEXT))
                .isInstanceOf(PostingRefusedException.class)
                .hasMessage("You are not allowed to reply to this post.");
        assertThat(expenses.spentByCategorySince(NOW).get(Category.X_REPLIES)).isEqualByComparingTo("0");
    }

    @Test
    void doesNotClaimToKnowTheOutcomeOfAnOutage() {
        for (int outage : new int[] {500, 503, 429}) {
            status = outage;
            assertThatThrownBy(() -> replies.publish(MENTION, TEXT)).isInstanceOf(ServiceUnavailableException.class);
        }
        assertThat(requests).as("no automatic retries").hasSize(3);
    }

    @Test
    void findsAReplyThatWasAlreadyPosted() {
        status = 200;
        body = """
                {"data":[
                  {"id":"2003","text":"x","created_at":"2026-12-17T09:59:00.000Z",
                   "referenced_posts":[{"type":"quoted","id":"1001"}]},
                  {"id":"2002","text":"y","created_at":"2026-12-17T09:58:00.000Z",
                   "referenced_posts":[{"type":"replied_to","id":"1001"}]}]}""";

        assertThat(replies.findReplyTo(MENTION, new ReplyText("y")))
                .contains(new Reply(new PostId("2002"), Instant.parse("2026-12-17T09:58:00Z")));
        assertThat(replies.findReplyTo(new PostId("999"), TEXT)).isEmpty();
        assertThat(requests.getFirst()).startsWith("GET /2/users/77/tweets?").contains("since_id=1001");
        assertThat(expenses.spentByCategorySince(NOW).get(Category.X_OWN_POSTS)).isEqualByComparingTo("0.004");
    }

    @Test
    void reconcilesTheFourthPageAndNeverPublishesDuringLookup() {
        status = 200;
        body = """
        {"data":[{"id":"2002","text":"y","created_at":"2026-12-17T09:58:00.000Z",
        "referenced_posts":[{"type":"replied_to","id":"1001"}]}]}""";
        pagesBeforeMatch = 3;
        assertThat(replies.findReplyTo(MENTION, new ReplyText("y"))).isPresent();
        assertThat(requests).hasSize(4).allMatch(r -> r.startsWith("GET "));
        assertThat(requests.getLast()).contains("pagination_token=p3");
        assertThatThrownBy(() -> replies.findReplyTo(MENTION, TEXT)).isInstanceOf(ServiceUnavailableException.class);
    }

    private static final String MATCH = """
        {"id":"2002","text":"y","created_at":"2026-12-17T09:58:00.000Z",
        "referenced_posts":[{"type":"replied_to","id":"1001"}]}
        """;

    @Test
    void keepsConflictingMatchesOpenEvenOnOnePage() {
        status = 200;
        body = """
            {"data":[%s,%s]}
            """.formatted(MATCH, MATCH.replace("2002", "2003"));
        assertThatThrownBy(() -> replies.findReplyTo(MENTION, new ReplyText("y")))
                .isInstanceOf(ServiceUnavailableException.class)
                .hasMessageContaining("multiple");
        assertThat(requests).allMatch(r -> r.startsWith("GET "));
    }

    @Test
    void refusesToConfirmOnAPartialPage() {
        status = 200;
        body = """
            {"data":[%s],"errors":[{"title":"Partial response"}]}
            """.formatted(MATCH);
        assertThatThrownBy(() -> replies.findReplyTo(MENTION, new ReplyText("y")))
                .isInstanceOf(ServiceUnavailableException.class)
                .hasMessageContaining("partial");
    }

    @Test
    void keepsTheFirstMatchAcrossRoundsAndDetectsAnotherOnTheNextPage() {
        status = 200;
        body = """
            {"data":[%s],"meta":{"next_token":"next"}}
            """.formatted(MATCH);
        var expected = new ReplyText("y");
        assertThatThrownBy(() -> replies.findReplyTo(MENTION, expected))
                .isInstanceOf(ServiceUnavailableException.class)
                .hasMessageContaining("incomplete");
        body = """
            {"data":[%s]}
            """.formatted(MATCH.replace("2002", "2003"));
        assertThatThrownBy(() -> replies.findReplyTo(MENTION, expected))
                .isInstanceOf(ServiceUnavailableException.class)
                .hasMessageContaining("multiple");
        assertThat(requests.getLast()).contains("pagination_token=next");
        assertThat(requests).allMatch(r -> r.startsWith("GET "));
    }

    @Test
    void confirmsASingleRepeatedMatchOnlyAfterAnEmptyLastPage() {
        status = 200;
        body = """
            {"data":[%s],"meta":{"next_token":"next"}}
            """.formatted(MATCH);
        var expected = new ReplyText("y");
        assertThatThrownBy(() -> replies.findReplyTo(MENTION, expected))
                .isInstanceOf(ServiceUnavailableException.class);
        body = "{}";
        assertThat(replies.findReplyTo(MENTION, expected))
                .contains(new Reply(new PostId("2002"), Instant.parse("2026-12-17T09:58:00Z")));
        assertThat(replies.findReplyTo(MENTION, expected)).isEmpty();
    }

    private int pagesBeforeMatch;

    private void handle(HttpExchange exchange) throws IOException {
        try (exchange) {
            requests.add("%s %s %s"
                    .formatted(
                            exchange.getRequestMethod(),
                            exchange.getRequestURI(),
                            new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8)));
            String page = requests.size() <= pagesBeforeMatch
                    ? "{\"meta\":{\"next_token\":\"p" + requests.size() + "\"}}"
                    : body;
            byte[] bytes = page.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(status, bytes.length);
            exchange.getResponseBody().write(bytes);
        }
    }
}
