package zone.ancap.mechamises.infrastructure.answering.adapter.in;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.StringJoiner;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicBoolean;
import org.jdbi.v3.core.Jdbi;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.core.io.ClassPathResource;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.json.JsonMapper;
import zone.ancap.mechamises.application.admin.service.ManageKeys;
import zone.ancap.mechamises.application.answering.port.in.Operations;
import zone.ancap.mechamises.application.answering.port.out.Inbox;
import zone.ancap.mechamises.application.answering.port.out.Literature;
import zone.ancap.mechamises.application.answering.service.*;
import zone.ancap.mechamises.application.inference.port.out.LanguageModel;
import zone.ancap.mechamises.application.xaccount.port.out.Connections;
import zone.ancap.mechamises.domain.admin.ApiKey.Permission;
import zone.ancap.mechamises.domain.answering.Language;
import zone.ancap.mechamises.domain.answering.ReviewCase;
import zone.ancap.mechamises.domain.answering.Source;
import zone.ancap.mechamises.domain.inference.Completion;
import zone.ancap.mechamises.domain.xaccount.*;
import zone.ancap.mechamises.infrastructure.answering.adapter.out.ModelReviewer;

@SpringBootTest(
        properties = {
            "mecha-mises.limits.daily-x-budget=25.00",
            "logging.level.zone.ancap.mechamises.application.answering.service.HandleMention=WARN"
        })
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
@Execution(ExecutionMode.SAME_THREAD)
class HeadlessRoundTest {
    @Autowired
    MockMvc mvc;

    @Autowired
    ManageKeys keys;

    @Autowired
    Jdbi db;

    @Autowired
    Inbox inbox;

    @Autowired
    Connections connections;

    @Autowired
    AnswerMentions answers;

    @Autowired
    Operations operations;

    @Autowired
    ReviewCases cases;

    @MockitoBean
    ModelReviewer reviewer;

    @MockitoBean
    MentionPolling schedule;

    @MockitoBean
    Literature wiki;

    @MockitoBean
    LanguageModel model;

    private static HttpServer x;
    private static final List<String> requests = new CopyOnWriteArrayList<>();
    private static final List<String> posts = new CopyOnWriteArrayList<>();
    private static final AtomicBoolean unavailable = new AtomicBoolean(true);

    private enum Scenario {
        PAGINATION,
        TIMEOUT,
        MANUAL,
        REVIEW
    }

    private static volatile Scenario scenario;
    private String bearer;

    @DynamicPropertySource
    static void redirectX(DynamicPropertyRegistry registry) throws IOException {
        x = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        x.createContext("/", HeadlessRoundTest::respond);
        x.start();
        registry.add(
                "mecha-mises.x.api-url",
                () -> "http://127.0.0.1:" + x.getAddress().getPort());
    }

    @AfterEach
    void shutdown() {
        if (x != null) x.stop(0);
    }

    @BeforeEach
    void prepare() throws Exception {
        requests.clear();
        posts.clear();
        unavailable.set(true);
        scenario = Scenario.PAGINATION;
        connect("77");
        authorize();
        automatic(true);
        var fixture = new JsonMapper().readValue(fixture("german-answer"), GermanAnswer.class);
        when(model.complete(any())).thenReturn(fixture.query(), fixture.answer());
        when(wiki.checkAvailable()).thenAnswer(call -> java.util.EnumSet.allOf(Language.class));
        when(wiki.find("Inflation", Language.GERMAN)).thenReturn(fixture.sources());
    }

    private record GermanAnswer(Completion query, List<Source> sources, Completion answer) {}

    private static String fixture(String name) throws IOException {
        return new ClassPathResource("scenarios/" + name + ".json").getContentAsString(StandardCharsets.UTF_8);
    }

    @Test
    void requiresAnIndependentSupportedReviewBeforePublishingAnUnverifiedAnswer() throws Exception {
        scenario = Scenario.REVIEW;
        mvc.perform(post("/api/v1/cases/policy")
                        .header("Authorization", bearer)
                        .contentType("application/json")
                        .content("""
                    {"account":"77","version":0,"reason":"NO_SOURCE_FOUND","useModel":true,
                    "allowPublish":true,"dailyLimit":1.00,"prompt":"Check evidence before resolving."}
                    """))
                .andExpect(status().isNoContent());
        when(wiki.find("Inflation", Language.GERMAN)).thenReturn(List.of());
        when(reviewer.evaluate(any(), any()))
                .thenReturn(new JsonMapper().readValue(fixture("review-supported"), ReviewCase.Evaluation.class));
        answers.run();
        assertThat(posts).isEmpty();
        mvc.perform(get("/api/v1/cases").header("Authorization", bearer))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.entries[0].item.reason").value("NO_SOURCE_FOUND"));
        cases.next();
        cases.next();
        verify(reviewer).evaluate(any(), any());
        checkPublished();
        assertThat(posts).hasSize(1);
    }

    @Test
    void manualModeKeepsTheDraftAndBudgetExhaustionStopsFurtherReads() throws Exception {
        scenario = Scenario.MANUAL;
        automatic(false);
        answers.run();
        mvc.perform(get("/api/v1/drafts").header("Authorization", bearer))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].text").value("Generated answer"));
        assertThat(posts).isEmpty();
        assertThat(requests).hasSize(1);
        mvc.perform(post("/api/v1/settings/spending")
                        .header("Authorization", bearer)
                        .contentType("application/json")
                        .content(fixture("stop-x-spending")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.xBudget").value(0));
        automatic(true);
        answers.run();
        assertThat(requests).hasSize(1);
        assertThat(number("SELECT count(*) FROM active_draft WHERE status='pending'"))
                .isOne();
    }

    @Test
    void recoversLostConfirmationOnTheFourthPageWithoutSendingAgain() throws Exception {
        scenario = Scenario.TIMEOUT;
        assertThatThrownBy(answers::run).isInstanceOf(ServiceUnavailableException.class);
        assertThat(posts).hasSize(1);
        var draft = db.withHandle(h -> h.createQuery("SELECT id FROM active_draft WHERE status='approved'")
                .mapTo(String.class)
                .one());
        var version = number("SELECT version FROM active_draft");
        var retry = post("/api/v1/drafts/{id}/post", draft)
                .header("Authorization", bearer)
                .header("Idempotency-Key", java.util.UUID.randomUUID().toString())
                .contentType("application/json")
                .content("{\"version\":" + version + ",\"retry\":true}");
        int before = requests.size();
        mvc.perform(retry).andExpect(status().isNoContent());
        checkPublished();
        assertThat(requests).hasSize(before + 4);
        assertThat(requests.getLast()).contains("pagination_token=fourth");
        mvc.perform(retry).andExpect(status().isConflict());
        keys.revoke(ManageKeys.Actor.operator("tester"), keys.list().getFirst().id());
        mvc.perform(retry).andExpect(status().isUnauthorized());
        assertThat(requests).hasSize(before + 4);
        assertThat(posts).hasSize(1);
    }

    @Test
    void resumesAfterOutageAndPostsOnlyOnceForTheCorrectAccount() throws Exception {
        assertThatThrownBy(answers::run).isInstanceOf(ServiceUnavailableException.class);
        assertThat(number("SELECT count(*) FROM active_mention")).isEqualTo(200);
        assertThat(number("SELECT count(*) FROM polling_state WHERE since_id IS NULL AND next_token='third'"))
                .isOne();
        assertThat(inbox.waiting()).isEmpty();
        verifyNoInteractions(model);
        assertThat(posts).isEmpty();

        unavailable.set(false);
        answers.run();
        assertThat(number("SELECT count(*) FROM active_mention")).isEqualTo(250);
        assertThat(
                        number(
                                "SELECT count(*) FROM active_poll_run WHERE pages=3 AND fetched=250 AND inserted=250 AND finished_at IS NOT NULL AND error IS NULL"))
                .isOne();
        assertThat(number("SELECT since_id FROM polling_state")).isEqualTo(1250);
        assertThat(number("SELECT count(*) FROM active_ignored_mention")).isEqualTo(249);
        assertThat(number("SELECT count(*) FROM active_ignored_mention WHERE mention_id='1002' AND reason='EXPIRED'"))
                .isOne();
        assertThat(
                        number(
                                "SELECT count(DISTINCT name) FROM active_processing_step WHERE mention_id='1001' AND status='done' AND name IN ('screening','limits','search_terms','wiki','reply','validation','publish')"))
                .isEqualTo(7);
        assertThat(inbox.waiting()).isEmpty();
        assertThat(posts).singleElement().asString().contains("Generated answer", "in_reply_to_tweet_id", "1001");
        verify(wiki).find("Inflation", Language.GERMAN);
        checkPublished();
        int calls = requests.size();
        mvc.perform(post("/api/v1/operations/stop").header("Authorization", bearer))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.stopped").value(true));
        answers.run();
        assertThat(requests).hasSize(calls);
        connect("88");
        mvc.perform(get("/api/v1/drafts/finished").header("Authorization", bearer))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());
        assertThat(number("SELECT count(*) FROM active_mention")).isZero();
        connect("77");
        checkPublished();
    }

    private void connect(String id) {
        var now = Instant.now();
        connections.connect(
                new XAccount(id, "mecha_mises"),
                new XTokens("fixture", "dummy", now.plusSeconds(3600)),
                now.minusSeconds(1200));
    }

    private void authorize() {
        bearer = "Bearer "
                + keys.create(
                                ManageKeys.Actor.operator("tester"),
                                "acceptance",
                                Set.of(Permission.OPERATE, Permission.READ, Permission.PUBLISH, Permission.CONFIGURE),
                                Instant.now().plusSeconds(1200))
                        .secret();
    }

    private void automatic(boolean enabled) throws Exception {
        mvc.perform(post("/api/v1/operations")
                        .header("Authorization", bearer)
                        .contentType("application/json")
                        .content("""
                {"account":"77","version":%d,"polling":true,"stopped":false,"automatic":%s,
                "intervalSeconds":60,"maxPauseSeconds":3600,"pageSize":100,"pagesPerRound":5,"maxAgeHours":24,"checkPages":5}
                """.formatted(operations.current().version(), enabled)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.automatic").value(enabled));
    }

    private void checkPublished() throws Exception {
        mvc.perform(get("/api/v1/drafts/finished").header("Authorization", bearer))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].reviewedBy").value(org.hamcrest.Matchers.startsWith("automatic, ")))
                .andExpect(jsonPath("$[0].replyId").value("3001"));
    }

    private int number(String sql) {
        return db.withHandle(h -> h.createQuery(sql).mapTo(Integer.class).one());
    }

    private static void respond(HttpExchange exchange) throws IOException {
        try (exchange) {
            var uri = exchange.getRequestURI();
            requests.add(uri.toString());
            switch (exchange.getRequestMethod() + " " + uri.getPath()) {
                case "GET /2/users/77/mentions" -> mentions(exchange, uri.getQuery());
                case "GET /2/users/77/tweets" -> timeline(exchange, uri.getQuery());
                case "GET /2/tweets/1001" ->
                    send(exchange, 200, "{\"data\":{\"id\":\"1001\",\"text\":\"Was ist Inflation?\"}}");
                case "POST /2/tweets" -> {
                    posts.add(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
                    if (scenario == Scenario.TIMEOUT) send(exchange, 504, "{\"title\":\"Gateway Timeout\"}");
                    else send(exchange, 201, "{\"data\":{\"id\":\"3001\",\"text\":\"Generated answer\"}}");
                }
                default -> send(exchange, 404, "{}");
            }
        }
    }

    private static void timeline(HttpExchange exchange, String query) throws IOException {
        if (posts.isEmpty()) {
            send(exchange, 200, "{\"meta\":{\"result_count\":0}}");
        } else if (query.contains("pagination_token=fourth")) {
            send(exchange, 200, fixture("posted-reply"));
        } else {
            String next = query.contains("pagination_token=third")
                    ? "fourth"
                    : query.contains("pagination_token=second") ? "third" : "second";
            send(exchange, 200, "{\"meta\":{\"result_count\":0,\"next_token\":\"" + next + "\"}}");
        }
    }

    private static void mentions(HttpExchange exchange, String query) throws IOException {
        if (scenario != Scenario.PAGINATION) send(exchange, 200, page(1001, 1, ""));
        else if (query.contains("pagination_token=third")) {
            if (unavailable.get()) send(exchange, 503, "{\"title\":\"Unavailable\"}");
            else send(exchange, 200, page(1050, 50, ""));
        } else if (query.contains("pagination_token=second")) send(exchange, 200, page(1150, 100, "third"));
        else send(exchange, 200, page(1250, 100, "second"));
    }

    private static String page(int high, int count, String next) {
        var data = new StringJoiner(",");
        for (int id = high; id > high - count; id--) {
            var text = id <= 1002 ? "@mecha_mises Was ist Inflation?" : "Another post";
            data.add("""
                {"id":"%d","author_id":"%d","lang":"de","text":"%s","created_at":"%s"}
                """.formatted(id, id + 10000, text, Instant.now().minusSeconds(id == 1002 ? 86400 : 90)));
        }
        String token = next.isEmpty() ? "" : ",\"next_token\":\"" + next + "\"";
        return """
            {"data":[%s],"meta":{"result_count":%d%s}}
            """.formatted(data, count, token);
    }

    private static void send(HttpExchange exchange, int code, String json) throws IOException {
        byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json");
        exchange.sendResponseHeaders(code, bytes.length);
        exchange.getResponseBody().write(bytes);
    }
}
