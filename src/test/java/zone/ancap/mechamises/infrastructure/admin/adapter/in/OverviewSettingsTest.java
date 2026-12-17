package zone.ancap.mechamises.infrastructure.admin.adapter.in;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.time.Instant;
import java.util.Locale;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import zone.ancap.mechamises.application.admin.service.ManageKeys;
import zone.ancap.mechamises.domain.admin.ApiKey.Permission;

@SpringBootTest
@AutoConfigureMockMvc
@org.springframework.test.annotation.DirtiesContext
class OverviewSettingsTest {
    @Autowired
    MockMvc mvc;

    @Autowired
    ManageKeys keys;

    @Autowired
    org.jdbi.v3.core.Jdbi db;

    @Test
    void appliesListSizeAcrossPagesAndUsesTheConfiguredRefreshInterval() throws Exception {
        db.useHandle(h -> h.execute("""
            INSERT INTO mention(x_account_id,id,author_id,text,language,addresses_bot,received_at)
            VALUES ('','1','42','One','ENGLISH',1,101),('','2','43','Two','ENGLISH',1,102)
            """));
        String token = token(Set.of(Permission.READ, Permission.CONFIGURE));
        mvc.perform(get("/api/v1/settings/overview").header("Authorization", token))
                .andExpect(jsonPath("$.retentionDays").value(0));
        mvc.perform(post("/settings/overview")
                        .with(user("admin"))
                        .with(csrf())
                        .param("version", "0")
                        .param("account", "")
                        .param("refreshSeconds", "4")
                        .param("pageSize", "1")
                        .param("retentionDays", "0"))
                .andExpect(redirectedUrl("/?overview=saved"));
        mvc.perform(get("/").with(user("admin")).locale(Locale.GERMAN))
                .andExpect(content().string(containsString("Übersicht und Aufbewahrung")))
                .andExpect(content().string(containsString("data-refresh=\"4\"")));
        mvc.perform(get("/api/v1/queues").header("Authorization", token))
                .andExpect(jsonPath("$.entries.length()").value(1))
                .andExpect(jsonPath("$.entries[0].id").value("2"))
                .andExpect(jsonPath("$.more").value(true));
        mvc.perform(get("/api/v1/queues?page=1").header("Authorization", token))
                .andExpect(jsonPath("$.entries[0].id").value("1"))
                .andExpect(jsonPath("$.more").value(false));
        String body = """
            {"version":1,"account":"","refreshSeconds":10,"pageSize":50,"retentionDays":30}
            """;
        mvc.perform(update(token(Set.of(Permission.READ)), body)).andExpect(status().isForbidden());
        mvc.perform(update(token, body.replace("50", "201"))).andExpect(status().isBadRequest());
        mvc.perform(update(token, body)).andExpect(jsonPath("$.version").value(2));
        mvc.perform(update(token, body)).andExpect(status().isConflict());
    }

    private org.springframework.test.web.servlet.RequestBuilder update(String token, String body) {
        return put("/api/v1/settings/overview")
                .header("Authorization", token)
                .contentType("application/json")
                .content(body);
    }

    private String token(Set<Permission> rights) {
        return "Bearer "
                + keys.create(
                                ManageKeys.Actor.operator("admin"),
                                "Overview",
                                rights,
                                Instant.now().plusSeconds(120))
                        .secret();
    }
}
