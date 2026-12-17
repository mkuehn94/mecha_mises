package zone.ancap.mechamises.infrastructure.answering.adapter.in;

import static org.assertj.core.api.Assertions.*;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;
import org.jdbi.v3.core.Jdbi;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import zone.ancap.mechamises.application.admin.service.ManageKeys;
import zone.ancap.mechamises.application.answering.port.out.*;
import zone.ancap.mechamises.application.inference.port.out.LanguageModel;
import zone.ancap.mechamises.application.xaccount.port.out.Connections;
import zone.ancap.mechamises.domain.admin.ApiKey.Permission;
import zone.ancap.mechamises.domain.answering.*;
import zone.ancap.mechamises.domain.inference.Completion;
import zone.ancap.mechamises.domain.xaccount.*;
import zone.ancap.mechamises.infrastructure.answering.adapter.out.XAccess;

@SpringBootTest
@AutoConfigureMockMvc
class GenerationControllerTest {
    @Autowired
    MockMvc mvc;

    @Autowired
    ManageKeys keys;

    @Autowired
    Jdbi db;

    @Autowired
    Drafts drafts;

    @Autowired
    Connections connections;

    @MockitoBean
    MentionPolling schedule;

    @MockitoBean
    XAccess x;

    @MockitoBean
    Literature wiki;

    @MockitoBean
    LanguageModel model;

    String bearer;
    String account;
    String mention;

    @BeforeEach
    void setup() {
        var now = Instant.now();
        account = Long.toString(Math.abs(UUID.randomUUID().getLeastSignificantBits()));
        mention = "1001";
        connections.connect(
                new XAccount(account, "mecha_mises"), new XTokens("fixture", "dummy", now.plusSeconds(3600)), now);
        db.useHandle(h -> {
            h.execute(
                    "INSERT INTO operations SELECT COALESCE(MAX(version),0)+1,?,1,0,1,60,3600,100,5,24,5,'admin',? FROM operations",
                    account,
                    now.toEpochMilli());
            h.execute(
                    """
                INSERT INTO mention (x_account_id,id,author_id,text,language,addresses_bot,received_at,created_at,failed_tries)
                VALUES (?,?,'11','@mecha_mises Was ist Inflation?','GERMAN',1,?,?,3)
                """,
                    account,
                    mention,
                    now.toEpochMilli(),
                    now.minusSeconds(400).toEpochMilli());
        });
        bearer = token(Set.of(Permission.READ, Permission.REVIEW));
        when(model.complete(any()))
                .thenReturn(
                        new Completion("Inflation", 1, 1, BigDecimal.ZERO),
                        new Completion("New reply", 1, 1, BigDecimal.ZERO));
        when(wiki.find("Inflation", Language.GERMAN)).thenReturn(List.of(new Source("New", "New evidence")));
    }

    private String token(Set<Permission> permissions) {
        return "Bearer "
                + keys.create(
                                ManageKeys.Actor.operator("tester"),
                                "Review",
                                permissions,
                                Instant.now().plusSeconds(120))
                        .secret();
    }

    private Draft draft() {
        var draft = Draft.write(
                new DraftId(UUID.randomUUID()),
                new PostId(mention),
                new ReplyText("Old reply"),
                List.of(new Source("Old", "Old evidence"), new Source("Second", "More")),
                Instant.now().minusSeconds(300));
        drafts.save(draft);
        return drafts.find(draft.id()).orElseThrow();
    }

    private void fail() {
        db.useHandle(h -> h.execute(
                "INSERT INTO ignored_mention VALUES (?,?,'11','GAVE_UP','provider offline',?)",
                account,
                mention,
                System.currentTimeMillis()));
    }

    @Test
    void regeneratingReplacesSourcesAndPreservesPreviousTextAndDeadline() throws Exception {
        var original = draft();
        String path = "/drafts/" + original.id().value() + "/regenerate";
        mvc.perform(post(path).with(user("admin")).with(csrf()).param("version", "0"))
                .andExpect(redirectedUrl("/drafts"));
        var latest = drafts.find(original.id()).orElseThrow();
        assertThat(latest.text().value()).isEqualTo("New reply");
        assertThat(latest.sources()).containsExactly(new Source("New", "New evidence"));
        assertThat(latest.writtenAt()).isEqualTo(original.writtenAt());
        assertThat(latest.revisions().getFirst().previous()).isEqualTo(original.text());
        mvc.perform(get("/drafts").with(user("admin")).locale(Locale.GERMAN))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Versionen vergleichen")))
                .andExpect(content().string(containsString("Old reply")));
        mvc.perform(post("/api/v1" + path)
                        .header("Authorization", bearer)
                        .contentType("application/json")
                        .content("{\"version\":0}"))
                .andExpect(status().isConflict());
        verify(model, times(2)).complete(any());
        verifyNoInteractions(x);
    }

    @Test
    void failedMentionCanBeRetriedOnceEvenWithAutomaticModeEnabled() throws Exception {
        fail();
        mvc.perform(get("/failed").with(user("admin")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("provider offline")));
        mvc.perform(get("/api/v1/failed").header("Authorization", bearer))
                .andExpect(jsonPath("$[0].attempts").value(3));
        var request = post("/api/v1/mentions/1001/reprocess")
                .header("Authorization", bearer)
                .contentType("application/json")
                .content("{\"account\":\"" + account + "\",\"attempts\":3}");
        mvc.perform(request).andExpect(status().isNoContent());
        mvc.perform(request).andExpect(status().isConflict());
        mvc.perform(get("/api/v1/failed").header("Authorization", bearer))
                .andExpect(jsonPath("$").isEmpty());
        assertThat(drafts.open())
                .singleElement()
                .satisfies(d -> assertThat(d.status()).isInstanceOf(Draft.Status.Pending.class));
        verifyNoInteractions(x);
    }

    @Test
    void expiredAndForeignAndReadOnlyRequestsNeverRunInference() throws Exception {
        fail();
        var path = "/api/v1/mentions/1001/reprocess";
        mvc.perform(post(path)
                        .header("Authorization", token(Set.of(Permission.READ)))
                        .contentType("application/json")
                        .content("{}"))
                .andExpect(status().isForbidden());
        mvc.perform(post(path)
                        .header("Authorization", bearer)
                        .contentType("application/json")
                        .content("{\"account\":\"another\",\"attempts\":3}"))
                .andExpect(status().isConflict());
        db.useHandle(h -> h.execute(
                "UPDATE mention SET created_at=? WHERE x_account_id=?",
                Instant.now().minusSeconds(86400).toEpochMilli(),
                account));
        mvc.perform(post("/mentions/1001/reprocess")
                        .with(user("admin"))
                        .with(csrf())
                        .param("account", account)
                        .param("attempts", "3"))
                .andExpect(redirectedUrl("/failed"));
        verifyNoInteractions(x, model, wiki);
    }

    @Test
    void failedRegenerationCannotReplaceOriginalOrOverwriteApprovedDrafts() throws Exception {
        var original = draft();
        var request = post("/api/v1/drafts/" + original.id().value() + "/regenerate")
                .header("Authorization", bearer)
                .contentType("application/json")
                .content("{\"version\":0}");
        when(wiki.find(any(), any())).thenThrow(new Literature.Outage(Language.GERMAN, null));
        mvc.perform(request).andExpect(status().isServiceUnavailable());
        assertThat(drafts.find(original.id())).contains(original);
        drafts.save(original.approve(new Operator("admin"), Instant.now()));
        mvc.perform(request).andExpect(status().isConflict());
        verify(model).complete(any());
        verifyNoInteractions(x);
    }

    @Test
    void unsuccessfulRetryRemainsIsolatedWithTheCorrectAttemptNumber() throws Exception {
        fail();
        when(wiki.find(any(), any())).thenThrow(new Literature.Outage(Language.GERMAN, null));
        var request = post("/api/v1/mentions/1001/reprocess")
                .header("Authorization", bearer)
                .contentType("application/json")
                .content("{\"account\":\"" + account + "\",\"attempts\":3}");
        mvc.perform(request).andExpect(status().isServiceUnavailable());
        mvc.perform(request).andExpect(status().isConflict());
        mvc.perform(get("/api/v1/failed").header("Authorization", bearer))
                .andExpect(jsonPath("$[0].attempts").value(4));
        db.useHandle(h -> assertThat(h.createQuery("SELECT DISTINCT attempt FROM active_processing_step")
                        .mapTo(Integer.class)
                        .list())
                .containsExactly(4));
        assertThat(drafts.open()).isEmpty();
        verifyNoInteractions(x);
    }
}
