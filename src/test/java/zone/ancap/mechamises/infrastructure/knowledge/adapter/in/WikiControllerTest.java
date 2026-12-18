package zone.ancap.mechamises.infrastructure.knowledge.adapter.in;

import static org.hamcrest.Matchers.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import zone.ancap.mechamises.application.admin.service.ManageKeys;
import zone.ancap.mechamises.application.admin.service.ManageKeys.Actor;
import zone.ancap.mechamises.domain.admin.ApiKey.Permission;

@SpringBootTest
@AutoConfigureMockMvc
class WikiControllerTest {
    @Autowired
    MockMvc mvc;

    @Autowired
    ManageKeys keys;

    @Autowired
    org.jdbi.v3.core.Jdbi db;

    @Test
    void explainsRejectedKeysInBothLanguages() throws Exception {
        db.useHandle(h -> h.execute("""
            INSERT INTO wiki_call(x_account_id,test,language,protocol,endpoint,tool,argument,started_at,status,result)
            VALUES ((SELECT account_id FROM current_bot),1,'EN','REST','https://wiki.example/api/v1/','ping','',42,'ERROR','HTTP 401')
            """));
        mvc.perform(get("/wikis").with(user("admin")).locale(Locale.GERMAN))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("HTTP 401 · Das Wiki hat den API-Schlüssel abgelehnt")));
        mvc.perform(get("/wikis").with(user("admin")).locale(Locale.ENGLISH))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("HTTP 401 · The wiki rejected the API key")));
    }

    @Test
    void exposesBothServersAndNeverReturnsTheApiKey() throws Exception {
        var auth = "Bearer "
                + keys.create(
                                Actor.operator("admin"),
                                "Wiki",
                                Set.of(Permission.CONFIGURE, Permission.READ),
                                Instant.now().plusSeconds(600))
                        .secret();
        mvc.perform(get("/wikis").with(user("admin")).locale(Locale.GERMAN))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Abfragen")))
                .andExpect(content().string(containsString("liberty-wiki-en")));
        String update = """
            {"language":"DE","version":0,"endpoint":"https://wiki.example.org/mcp","enabled":true,
             "timeoutSeconds":8,"maxHits":12,"maxPassages":4,"ignoredHeadings":"Quellen","apiKey":"test-secret-abc",
             "action":"SAVE"}
            """;
        mvc.perform(post("/api/v1/wikis")
                        .header("Authorization", auth)
                        .contentType("application/json")
                        .content(update))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("test-secret-abc"))));
        mvc.perform(post("/api/v1/wikis")
                        .header("Authorization", auth)
                        .contentType("application/json")
                        .content(update))
                .andExpect(status().isConflict());
        mvc.perform(post("/wikis")
                        .with(user("admin"))
                        .with(csrf())
                        .param("language", "DE")
                        .param("protocol", "REST")
                        .param("enabled", "true")
                        .param("version", "0")
                        .param("endpoint", "https://wiki.example.org/api/v1/")
                        .param("timeoutSeconds", "10")
                        .param("maxHits", "80")
                        .param("maxPassages", "3")
                        .param("action", "SAVE")
                        .param("apiKey", "test-secret-rest"))
                .andExpect(redirectedUrl("/wikis?saved"));
        mvc.perform(post("/api/v1/wikis")
                        .header("Authorization", auth)
                        .contentType("application/json")
                        .content(update.replace("\"DE\"", "\"EN\",\"protocol\":\"REST\"")
                                .replace("/mcp", "/api/v1/")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[3].server.protocol").value("REST"))
                .andExpect(jsonPath("$[3].server.language").value("EN"));
        mvc.perform(get("/api/v1/wikis").header("Authorization", auth))
                .andExpect(jsonPath("$.servers.length()").value(4))
                .andExpect(jsonPath("$.servers[0].server.protocol").value("MCP"))
                .andExpect(jsonPath("$.servers[2].server.protocol").value("REST"))
                .andExpect(jsonPath("$.servers[2].server.endpoint").value("https://wiki.example.org/api/v1/"))
                .andExpect(content().string(not(containsString("test-secret-rest"))))
                .andExpect(jsonPath("$.servers[0].server.endpoint").value("https://wiki.example.org/mcp"))
                .andExpect(jsonPath("$.servers[0].keyConfigured").value(true))
                .andExpect(content().string(not(containsString("test-secret-abc"))));
        mvc.perform(get("/wikis").with(user("admin")).locale(Locale.ENGLISH))
                .andExpect(content().string(containsString("wiki.example.org")))
                .andExpect(content().string(containsString("Fallback")))
                .andExpect(content().string(not(containsString("test-secret-rest"))))
                .andExpect(content().string(not(containsString("test-secret-abc"))));
    }
}
