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
import java.net.URLDecoder;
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
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import zone.ancap.mechamises.application.answering.service.ServiceUnavailableException;
import zone.ancap.mechamises.application.xaccount.port.out.Connections;
import zone.ancap.mechamises.application.xaccount.service.CurrentAccess;
import zone.ancap.mechamises.application.xaccount.service.XUnavailableException;
import zone.ancap.mechamises.domain.answering.AuthorId;
import zone.ancap.mechamises.domain.answering.Language;
import zone.ancap.mechamises.domain.answering.Mention;
import zone.ancap.mechamises.domain.answering.ParentPost;
import zone.ancap.mechamises.domain.answering.PostId;
import zone.ancap.mechamises.domain.answering.PostText;
import zone.ancap.mechamises.domain.audit.Provider;
import zone.ancap.mechamises.domain.xaccount.XAccount;
import zone.ancap.mechamises.infrastructure.audit.adapter.out.JdbiExpenses;
import zone.ancap.mechamises.infrastructure.config.TestDatabase;

@ExtendWith(OutputCaptureExtension.class)
class XMentionsTest {

    private static final Instant NOW = Instant.parse("2026-12-17T10:00:00Z");

    private final List<String> requests = new ArrayList<>();
    private final Connections connections = mock();
    private final CurrentAccess access = mock();
    private final JdbiExpenses expenses = new JdbiExpenses(TestDatabase.create());
    private HttpServer server;
    private int status = 200;
    private String body = """
            {"meta":{"result_count":0}}""";
    private XMentions mentions;

    @BeforeEach
    void startServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/", this::handle);
        server.start();
        when(connections.account()).thenReturn(Optional.of(new XAccount("77", "mecha_mises")));
        when(connections.connectedSince()).thenReturn(Optional.of(Instant.parse("2026-12-17T09:00:00.123Z")));
        when(access.token()).thenReturn("access");
        URI apiUrl = URI.create("http://localhost:" + server.getAddress().getPort());
        mentions = new XMentions(
                new XAccess(apiUrl, connections, access),
                ReservationsTest.forTest(expenses),
                connections,
                expenses,
                Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @AfterEach
    void stopServer() {
        server.stop(0);
    }

    @Test
    void readsAMentionWithItsParentPost() {
        body = """
                {"data":[{"id":"1002","author_id":"42","lang":"de","text":"@jemand @mecha_mises stimmt das?","display_text_range":[8,32],
                  "referenced_posts":[{"type":"quoted","id":"901"},{"type":"replied_to","id":"900"}]}],
                 "includes":{"posts":[{"id":"901","text":"quoted"},{"id":"900","text":"Steuern &amp; Raub"}]},
                 "meta":{"result_count":1,"newest_id":"1002"}}""";

        assertThat(mentions.page(Optional.of(new PostId("1001")), null, null, 100)
                        .mentions())
                .containsExactly(new Mention(
                        new PostId("1002"),
                        new AuthorId("42"),
                        new PostText("@jemand @mecha_mises stimmt das?"),
                        Language.GERMAN,
                        Optional.of(new ParentPost(new PostId("900"), new PostText("Steuern & Raub"))),
                        true));
        assertThat(requests)
                .singleElement()
                .asString()
                .startsWith("GET /2/users/77/mentions?")
                .endsWith("Bearer access")
                .contains("since_id=1001", "max_results=100", "expansions=referenced_posts")
                .doesNotContain("start_time");
    }

    @Test
    void readsLongPostsInFullAndTreatsOtherLanguagesAsEnglish() {
        body = """
                {"data":[{"id":"1002","author_id":"42","lang":"fr","text":"short…","note_post":{"text":"the long text"},
                  "referenced_posts":[{"type":"replied_to","id":"deleted"}]}]}""";

        assertThat(mentions.page(Optional.empty(), null, null, 100).mentions())
                .singleElement()
                .satisfies(mention -> {
                    assertThat(mention.text().value()).isEqualTo("the long text");
                    assertThat(mention.language()).isEqualTo(Language.ENGLISH);
                    assertThat(mention.parent()).isEmpty();
                });
    }

    @Test
    void recognisesATagThatXAddedByItself() {
        assertThat(isAddressed("@mecha_mises thanks!", "[13,20]")).isFalse();
        assertThat(isAddressed("@other @mecha_mises thanks!", "[20,27]")).isFalse();
        assertThat(isAddressed("@mecha_mises_fan hi", "[0,19]")).isFalse();

        assertThat(isAddressed("@other @mecha_mises is this true?", "[7,33]")).isTrue();
        assertThat(isAddressed("@mecha_mises sure, but @Mecha_Mises why?", "[13,40]"))
                .isTrue();
    }

    @Test
    void doesNotTrustLeadingTagsIfXDoesNotSayWhichOnesItAdded(CapturedOutput output) {
        assertThat(isAddressed("@other @mecha_mises thanks!", "null")).isFalse();
        assertThat(output).contains("WARN", "visible text");

        assertThat(isAddressed("@other what does @mecha_mises say?", "null")).isTrue();
    }

    @Test
    void startsWithMentionsFromAfterTheAccountWasConnected() {
        assertThat(mentions.page(Optional.empty(), null, null, 100).mentions()).isEmpty();

        assertThat(requests.getFirst())
                .contains("start_time=2026-12-17T09:00:00Z")
                .doesNotContain("since_id");
    }

    @Test
    void recordsWhatReadingCosts() {
        body = """
                {"data":[{"id":"1","author_id":"42","text":"a"},{"id":"2","author_id":"42","text":"b"}],
                 "includes":{"posts":[{"id":"900","text":"parent"}]}}""";

        mentions.page(Optional.empty(), null, null, 100).mentions();

        assertThat(expenses.spentSince(NOW, Provider.X)).isEqualByComparingTo("0.007");
    }

    @Test
    void followsEvenShortPagesWithAContinuationToken() {
        body = """
 {"data":[{"id":"11","author_id":"42","text":"a","created_at":"2026-12-17T09:14:00Z"}],"meta":{"next_token":"abc"}}""";
        var first = mentions.page(Optional.empty(), null, NOW, 50);
        assertThat(first.items().getFirst().createdAt()).isEqualTo(Instant.parse("2026-12-17T09:14:00Z"));
        assertThat(first.next()).isEqualTo("abc");
        mentions.page(Optional.empty(), first.next(), NOW, 50);
        assertThat(requests.getLast()).contains("pagination_token=abc", "max_results=50", "end_time=");
    }

    @Test
    void reportsEveryProblemWithXAsAnOutage() {
        status = 503;
        assertUnavailable();
        status = 402;
        assertUnavailable();
        assertThat(requests).as("no automatic retries").hasSize(2);

        when(access.token()).thenThrow(new XUnavailableException("down", null));
        assertUnavailable();
    }

    @Test
    void knowsWhetherAnAccountIsConnected() {
        assertThat(mentions.isConnected()).isTrue();

        when(connections.account()).thenReturn(Optional.empty());
        assertThat(mentions.isConnected()).isFalse();
    }

    @Test
    void resumesAfterAnOutageWithoutExposingAPartialWindow() {
        var db = TestDatabase.create();
        var clock = Clock.fixed(NOW, ZoneOffset.UTC);
        var inbox = new JdbiInbox(db, clock);
        var allowance = new java.util.concurrent.atomic.AtomicInteger(1);
        var ops = new JdbiOperations(db, true, java.time.Duration.ofSeconds(60), java.time.Duration.ofHours(1));
        var source = new PagedMentions(mentions, db, inbox, () -> allowance.getAndDecrement() > 0, clock, ops);
        body = """
        {"data":[{"id":"1003","author_id":"42","text":"c"}],"meta":{"next_token":"part2"}}""";
        source.fetch();
        assertThat(inbox.waiting()).isEmpty();
        status = 503;
        allowance.set(2);
        assertThatThrownBy(source::fetch).isInstanceOf(ServiceUnavailableException.class);
        status = 200;
        body = """
        {"data":[{"id":"1002","author_id":"42","text":"b"},{"id":"1001","author_id":"42","text":"a"}]}""";
        var resumed = new PagedMentions(mentions, db, inbox, () -> true, clock, ops);
        resumed.fetch();
        assertThat(requests.getLast()).contains("pagination_token=part2");
        assertThat(inbox.waiting()).extracting(m -> m.id().value()).containsExactly("1001", "1002", "1003");
        body = "{}";
        resumed.fetch();
        assertThat(requests.getLast()).contains("since_id=1003").doesNotContain("pagination_token");
    }

    @Test
    void replacesAnExpiredPartialWindowAndStaleCursor() {
        var db = TestDatabase.create();
        var clock = Clock.fixed(NOW, ZoneOffset.UTC);
        var ops = new JdbiOperations(db, true, java.time.Duration.ofSeconds(60), java.time.Duration.ofHours(1));
        var source = new PagedMentions(mentions, db, new JdbiInbox(db, clock), () -> true, clock, ops);
        db.useHandle(h -> {
            h.execute("INSERT INTO poll_run(id,x_account_id,started_at) VALUES (10,'',100)");
            h.execute(
                    "INSERT INTO polling_state(x_account_id,since_id,poll_id,started_at,next_token) VALUES ('','1',10,100,'stale')");
            h.execute(
                    "INSERT INTO mention(x_account_id,id,author_id,text,language,addresses_bot,received_at) VALUES ('','1','42','old','ENGLISH',1,99)");
        });
        body = "{}";
        source.fetch();
        assertThat(requests.getLast()).contains("start_time=").doesNotContain("since_id", "pagination_token");
        db.useHandle(h -> assertThat(h.createQuery("SELECT error FROM poll_run WHERE id=10")
                        .mapTo(String.class)
                        .one())
                .isEqualTo("EXPIRED"));
    }

    private boolean isAddressed(String reply, String visibleRange) {
        body = """
                {"data":[{"id":"1","author_id":"42","text":"%s","display_text_range":%s,
                  "referenced_posts":[{"type":"replied_to","id":"900"}]}]}""".formatted(reply, visibleRange);
        return mentions.page(Optional.empty(), null, null, 100)
                .mentions()
                .getFirst()
                .addressesBot();
    }

    private void assertUnavailable() {
        assertThatThrownBy(
                        () -> mentions.page(Optional.empty(), null, null, 100).mentions())
                .isInstanceOf(ServiceUnavailableException.class)
                .hasMessage("Unavailable: X");
    }

    private void handle(HttpExchange exchange) throws IOException {
        try (exchange) {
            String query = URLDecoder.decode(exchange.getRequestURI().toString(), StandardCharsets.UTF_8);
            requests.add("%s %s %s"
                    .formatted(
                            exchange.getRequestMethod(),
                            query,
                            exchange.getRequestHeaders().getFirst("Authorization")));
            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(status, bytes.length);
            exchange.getResponseBody().write(bytes);
        }
    }
}
