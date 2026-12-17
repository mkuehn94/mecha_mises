package zone.ancap.mechamises.infrastructure.answering.adapter.in;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.time.Instant;
import java.util.*;
import org.jdbi.v3.core.Jdbi;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import zone.ancap.mechamises.application.admin.service.ManageKeys;
import zone.ancap.mechamises.application.admin.service.ManageKeys.Actor;
import zone.ancap.mechamises.application.answering.port.out.ReplyPublisher;
import zone.ancap.mechamises.domain.admin.ApiKey.Permission;
import zone.ancap.mechamises.domain.answering.*;

@SpringBootTest(properties = "reconciliation.ui.test=true")
@AutoConfigureMockMvc
class ReconciliationTest {
    @Autowired
    MockMvc mvc;

    @Autowired
    ManageKeys keys;

    @Autowired
    Jdbi db;

    @MockitoBean
    ReplyPublisher publisher;

    @Test
    void savesRuntimeSettingsAndChecksAnUncertainReplyWithoutRepublishing() throws Exception {
        String id = UUID.randomUUID().toString();
        db.useHandle(h -> {
            h.execute(
                    "INSERT INTO mention(x_account_id,id,author_id,text,language,addresses_bot,received_at) VALUES ('','1','9','A question','ENGLISH',1,1)");
            h.execute(
                    "INSERT INTO draft(x_account_id,id,mention_id,text,status,written_at,reviewed_at,reviewed_by) VALUES ('',?,'1','answer','approved',1,2,'admin')",
                    id);
            h.execute(
                    "INSERT INTO publication_request VALUES(?,?,0,'operator',0)",
                    UUID.randomUUID().toString(),
                    id);
        });
        String auth = "Bearer "
                + keys.create(
                                Actor.operator("admin"),
                                "Reviewer",
                                Set.of(Permission.REVIEW, Permission.READ, Permission.CONFIGURE),
                                Instant.now().plusSeconds(1200))
                        .secret();
        mvc.perform(get("/drafts").with(user("admin")).locale(Locale.GERMAN))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Veröffentlichung prüfen")));
        mvc.perform(post("/drafts/checks")
                        .with(user("admin"))
                        .with(csrf())
                        .param("account", "")
                        .param("version", "0")
                        .param("enabled", "false")
                        .param("maxAttempts", "3")
                        .param("initialDelaySeconds", "5")
                        .param("intervalSeconds", "240")
                        .param("pageSize", "15"))
                .andExpect(redirectedUrl("/drafts?configured"));
        mvc.perform(get("/api/v1/settings/reconciliation").header("Authorization", auth))
                .andExpect(jsonPath("$.enabled").value(false))
                .andExpect(jsonPath("$.pageSize").value(15));
        mvc.perform(post("/api/v1/drafts/" + id + "/check").header("Authorization", auth))
                .andExpect(jsonPath("$.status").value("NOT_FOUND"));
        mvc.perform(get("/api/v1/drafts/checks").header("Authorization", auth))
                .andExpect(jsonPath("$[0].attempts").value(0))
                .andExpect(jsonPath("$[0].status").value("NOT_FOUND"));
        when(publisher.findReplyTo(any(), any())).thenReturn(Optional.of(new Reply(new PostId("88"), Instant.now())));
        mvc.perform(post("/drafts/" + id + "/check").with(user("tester")).with(csrf()))
                .andExpect(redirectedUrl("/drafts?checked=FOUND"));
        mvc.perform(get("/api/v1/drafts/checks").header("Authorization", auth))
                .andExpect(jsonPath("$").isEmpty());
        verify(publisher, never()).publish(any(), any());
    }
}
