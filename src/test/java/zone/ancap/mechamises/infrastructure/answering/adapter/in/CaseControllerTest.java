package zone.ancap.mechamises.infrastructure.answering.adapter.in;

import static org.hamcrest.Matchers.containsString;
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
import org.springframework.test.web.servlet.MockMvc;
import zone.ancap.mechamises.application.admin.service.ManageKeys;
import zone.ancap.mechamises.application.admin.service.ManageKeys.Actor;
import zone.ancap.mechamises.domain.admin.ApiKey.Permission;

@SpringBootTest(properties = "case.ui.test=true")
@AutoConfigureMockMvc
class CaseControllerTest {
    @Autowired
    MockMvc mvc;

    @Autowired
    ManageKeys keys;

    @Autowired
    Jdbi db;

    @Test
    void operatorCanTakeOverAndApiCanConvertToDraftButCannotEnableAutomaticPosting() throws Exception {
        db.useHandle(h -> {
            h.execute(
                    "INSERT INTO mention(x_account_id,id,author_id,text,language,addresses_bot,received_at) VALUES ('','1','9','A question','ENGLISH',1,?)",
                    System.currentTimeMillis());
            h.execute(
                    "INSERT INTO ignored_mention VALUES ('','1','9','NO_SOURCE_FOUND','detail',?)",
                    System.currentTimeMillis());
        });
        mvc.perform(post("/cases/policy")
                        .with(user("admin"))
                        .with(csrf())
                        .param("account", "")
                        .param("reason", "NO_SOURCE_FOUND")
                        .param("version", "0")
                        .param("dailyLimit", "0.11")
                        .param("prompt", "Check sources"))
                .andExpect(redirectedUrl("/cases?saved"));
        String token = "Bearer "
                + keys.create(
                                Actor.operator("admin"),
                                "Reviewer",
                                Set.of(Permission.REVIEW, Permission.READ),
                                Instant.now().plusSeconds(1200))
                        .secret();
        mvc.perform(get("/cases").with(user("admin")).locale(Locale.GERMAN))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("A question")));
        mvc.perform(post("/cases")
                        .with(user("admin"))
                        .with(csrf())
                        .param("account", "")
                        .param("mention", "1")
                        .param("action", "TAKE")
                        .param("revision", "0")
                        .param("text", "Edited"))
                .andExpect(redirectedUrl("/cases?saved"));
        mvc.perform(get("/api/v1/cases").header("Authorization", token))
                .andExpect(jsonPath("$.entries[0].item.text").value("Edited"));
        mvc.perform(post("/api/v1/cases/policy").header("Authorization", token)).andExpect(status().isForbidden());
        mvc.perform(post("/api/v1/cases")
                        .header("Authorization", token)
                        .contentType("application/json")
                        .content("""
             {"account":"","mention":"1","revision":1,"action":"DRAFT","text":"Final suggestion"}
             """))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/cases").header("Authorization", token))
                .andExpect(jsonPath("$.entries").isEmpty());
        mvc.perform(get("/cases").param("mention", "1").with(user("admin")))
                .andExpect(content().string(containsString("Final suggestion")));
    }
}
