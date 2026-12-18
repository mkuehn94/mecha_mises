package zone.ancap.mechamises.infrastructure.answering.adapter.in;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.Mockito.any;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.jdbi.v3.core.Jdbi;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import zone.ancap.mechamises.application.admin.service.ManageKeys;
import zone.ancap.mechamises.application.answering.port.out.Literature;
import zone.ancap.mechamises.application.inference.port.in.ModelSelection;
import zone.ancap.mechamises.application.inference.port.out.LanguageModel;
import zone.ancap.mechamises.application.knowledge.service.QueryContext;
import zone.ancap.mechamises.domain.admin.ApiKey.Permission;
import zone.ancap.mechamises.domain.answering.Language;
import zone.ancap.mechamises.domain.answering.Source;
import zone.ancap.mechamises.domain.inference.Completion;
import zone.ancap.mechamises.domain.inference.ModelRequest;
import zone.ancap.mechamises.domain.inference.Purpose;
import zone.ancap.mechamises.infrastructure.answering.adapter.out.ChatHistory;
import zone.ancap.mechamises.infrastructure.answering.adapter.out.XAccess;

@SpringBootTest
@AutoConfigureMockMvc
class ChatControllerTest {
    @Autowired
    MockMvc mvc;

    @Autowired
    ChatHistory history;

    @Autowired
    ManageKeys keys;

    @Autowired
    Jdbi db;

    @MockitoBean
    XAccess x;

    @MockitoBean
    Literature wiki;

    @MockitoBean
    LanguageModel model;

    private void simulate() {
        when(model.complete(any()))
                .thenReturn(
                        new Completion("Inflation", 1, 1, BigDecimal.ZERO),
                        new Completion("Generated answer", 1, 1, BigDecimal.ZERO));
        when(wiki.find("Inflation", Language.GERMAN)).thenAnswer(invocation -> {
            assertThat(QueryContext.TEST.get()).isTrue();
            assertThat(QueryContext.MENTION.get()).startsWith("test-");
            return List.of(new Source("German wiki", "Source text"));
        });
    }

    @Test
    void editAndAnswerWithoutAnyXCalls() throws Exception {
        simulate();
        mvc.perform(post("/chat").with(user("admin")).with(csrf())).andExpect(status().is3xxRedirection());
        var chat = history.conversations("admin").getFirst();
        String path = "/chat/" + chat.id();
        mvc.perform(post(path + "/ask")
                        .with(user("admin"))
                        .with(csrf())
                        .param("text", "Was ist Inflation?")
                        .param("language", ""))
                .andExpect(status().is3xxRedirection());
        mvc.perform(get("/chat").with(user("admin")).locale(Locale.GERMAN))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Generated answer")))
                .andExpect(content().string(containsString("Source text")));
        var pending = history.messages(chat).getFirst();
        assertThat(pending.status()).isEqualTo("pending");
        mvc.perform(post(path + "/" + pending.id() + "/decide")
                        .with(user("admin"))
                        .with(csrf())
                        .param("deny", "false")
                        .param("text", "Approved"))
                .andExpect(status().is3xxRedirection());
        mvc.perform(get("/chat").with(user("admin")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Approved")));
        mvc.perform(get("/chat").param("id", chat.id()).with(user("second"))).andExpect(status().isNotFound());
        assertThat(history.parent(chat, pending.id()).orElseThrow().text().value())
                .isEqualTo("User: @mecha_mises Was ist Inflation?\nMecha Mises: Approved");
        verifyNoInteractions(x);
    }

    @Test
    void automaticApiConversationUsesLocalStorageOnly() throws Exception {
        simulate();
        var key = keys.create(
                ManageKeys.Actor.operator("tester"),
                "Chat",
                Set.of(Permission.READ, Permission.REVIEW),
                Instant.now().plusSeconds(120));
        String bearer = "Bearer " + key.secret();
        mvc.perform(post("/api/v1/chat")
                        .header("Authorization", bearer)
                        .contentType("application/json")
                        .content("{\"automatic\":true}"))
                .andExpect(status().isOk());
        String path = "/api/v1/chat/"
                + history.conversations(key.key().actorName()).getFirst().id();
        mvc.perform(post(path + "/ask")
                        .header("Authorization", bearer)
                        .contentType("application/json")
                        .content("{\"text\":\"Was ist Inflation?\",\"language\":\"GERMAN\"}"))
                .andExpect(status().isNoContent());
        mvc.perform(get(path).header("Authorization", bearer))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].status").value("answered"))
                .andExpect(jsonPath("$[0].answer").value("Generated answer"));
        verifyNoInteractions(x);
        Integer live = db.withHandle(h ->
                h.createQuery("SELECT count(*) FROM draft").mapTo(Integer.class).one());
        assertThat(live).isZero();
    }

    @Test
    void followUpQuestionsKnowTheWholeConversation() throws Exception {
        var chat = history.require("talker", history.create("talker", true));
        when(wiki.find(any(), any())).thenReturn(List.of(new Source("Wiki", "Text")));
        List<String> inputs = new ArrayList<>();
        when(model.complete(any())).thenAnswer(call -> {
            ModelRequest request = call.getArgument(0);
            inputs.add(request.input());
            return new Completion("Reply " + inputs.size(), 1, 1, BigDecimal.ZERO);
        });

        ask(chat.id(), "What is money in economics?", "");
        ask(chat.id(), "Who said that first?", lastMessage(chat));
        ask(chat.id(), "And in which book?", lastMessage(chat));

        assertThat(inputs.getLast())
                .contains("What is money in economics?", "Reply 2", "Who said that first?", "Reply 4");
        mvc.perform(get("/chat").param("id", chat.id()).with(user("talker")))
                .andExpect(content().string(containsString("value=\"" + lastMessage(chat) + "\" selected")));
    }

    private void ask(String chat, String text, String parent) throws Exception {
        mvc.perform(post("/chat/" + chat + "/ask")
                        .with(user("talker"))
                        .with(csrf())
                        .param("text", text)
                        .param("parent", parent))
                .andExpect(status().is3xxRedirection());
    }

    private String lastMessage(ChatHistory.Conversation chat) {
        return history.messages(chat).getLast().id();
    }

    @Autowired
    ModelSelection selection;

    @Test
    void reviewUsesConfiguredModelInsideTestConversationOnly() throws Exception {
        var key = keys.create(
                ManageKeys.Actor.operator("tester"),
                "Review",
                Set.of(Permission.READ, Permission.REVIEW),
                Instant.now().plusSeconds(120));
        var bearer = "Bearer " + key.secret();
        var owner = key.key().actorName();
        var chat = history.require(owner, history.create(owner, true));
        var path = "/api/v1/chat/" + chat.id();
        when(model.complete(any())).thenAnswer(inv -> {
            ModelRequest request = inv.getArgument(0);
            if (request.purpose() != Purpose.REVIEW) return new Completion("Inflation", 1, 1, BigDecimal.ZERO);
            assertThat(QueryContext.TEST.get()).isTrue();
            assertThat(QueryContext.MENTION.get()).startsWith("test-");
            assertThat(request.model()).isEqualTo(selection.current().models().review());
            assertThat(request.input()).contains("German wiki");
            return new Completion("RESOLVED\nReviewed answer\nEvidence from German wiki", 1, 1, BigDecimal.ONE);
        });
        when(wiki.find("@mecha_mises Was ist Inflation?", Language.GERMAN))
                .thenReturn(List.of(new Source("German wiki", "Reviewed source")));
        mvc.perform(post(path + "/ask")
                        .header("Authorization", bearer)
                        .contentType("application/json")
                        .content("{\"text\":\"Was ist Inflation?\",\"language\":\"GERMAN\"}"))
                .andExpect(status().isNoContent());
        var item = history.messages(chat).getFirst();
        assertThat(item.status()).isEqualTo("review");
        var review = path + "/" + item.id() + "/review";
        mvc.perform(post(review).header("Authorization", bearer)).andExpect(status().isNoContent());
        mvc.perform(get(path).header("Authorization", bearer))
                .andExpect(jsonPath("$[0].status").value("pending"))
                .andExpect(jsonPath("$[0].answer").value("Reviewed answer"))
                .andExpect(jsonPath("$[0].sources[0].title").value("German wiki"));
        assertThat(history.messages(chat).getFirst().steps())
                .anyMatch(step -> step.name().equals("case_review"));
        mvc.perform(post(review).header("Authorization", bearer)).andExpect(status().isConflict());
        verifyNoInteractions(x);
        db.useHandle(h -> assertThat(h.createQuery(
                                "SELECT (SELECT count(*) FROM draft)+(SELECT count(*) FROM case_event)+(SELECT count(*) FROM processing_step)")
                        .mapTo(Integer.class)
                        .one())
                .isZero());
    }

    @Test
    void unavailableEvidenceKeepsChatOpenForOperator() throws Exception {
        var chat = history.require("human", history.create("human", false));
        var path = "/chat/" + chat.id();
        when(model.complete(any())).thenReturn(new Completion("Empty search", 1, 1, BigDecimal.ZERO));
        mvc.perform(post(path + "/ask").with(user("human")).with(csrf()).param("text", "Was ist Inflation?"))
                .andExpect(status().is3xxRedirection());
        String action = path + "/" + history.messages(chat).getFirst().id() + "/review";
        mvc.perform(get("/chat").with(user("human")).locale(Locale.GERMAN))
                .andExpect(content().string(containsString("Prüfmodell")));
        mvc.perform(post(action).with(user("other")).with(csrf())).andExpect(status().isNotFound());
        mvc.perform(post(action).with(user("human")).with(csrf())).andExpect(status().is3xxRedirection());
        var deferred = history.messages(chat).getFirst();
        assertThat(deferred.status()).isEqualTo("review");
        assertThat(deferred.reason()).contains("DEFER");
        verifyNoInteractions(x);
    }
}
