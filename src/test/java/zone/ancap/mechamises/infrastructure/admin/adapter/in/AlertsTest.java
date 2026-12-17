package zone.ancap.mechamises.infrastructure.admin.adapter.in;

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
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;
import zone.ancap.mechamises.application.admin.port.in.Alerts;
import zone.ancap.mechamises.application.admin.service.ManageKeys;
import zone.ancap.mechamises.domain.admin.ApiKey.Permission;

@SpringBootTest(properties = "mecha-mises.x.token-encryption-key=0123456789abcdef0123456789abcdef")
@AutoConfigureMockMvc
@DirtiesContext
class AlertsTest {
    @org.springframework.test.context.bean.override.mockito.MockitoBean
    AlertMonitor monitor;

    @Autowired
    MockMvc mvc;

    @Autowired
    Alerts alerts;

    @Autowired
    ManageKeys keys;

    @Test
    void linksCasesFromDashboardAndPreservesHistory() throws Exception {
        alerts.reconcile(Map.of("cases", "3"));
        var id = alerts.active().getFirst().id();
        mvc.perform(get("/").with(user("admin"))).andExpect(content().string(containsString("/cases")));
        mvc.perform(post("/alerts/" + id + "/ack").with(user("admin")).with(csrf()))
                .andExpect(redirectedUrl("/alerts"));
        mvc.perform(get("/alerts").with(user("admin")).locale(Locale.GERMAN))
                .andExpect(content().string(containsString("Gelesen")));
        alerts.reconcile(Map.of());
        mvc.perform(get("/alerts").with(user("admin")).locale(Locale.ENGLISH))
                .andExpect(content().string(containsString("Flagged cases")));
    }

    @Test
    void updatesNotificationsThroughFormsAndRestWithoutLeakingTheToken() throws Exception {
        var auth = "Bearer "
                + keys.create(
                                ManageKeys.Actor.operator("admin"),
                                "Alert tests",
                                Set.of(Permission.OPERATE, Permission.READ),
                                Instant.now().plusSeconds(120))
                        .secret();
        mvc.perform(post("/alerts")
                        .with(user("admin"))
                        .with(csrf())
                        .param("revision", "0")
                        .param("chat", "-123")
                        .param("token", "11111:secret_for_testing")
                        .param("warning", "88")
                        .param("backlog", "10")
                        .param("staleMinutes", "5"))
                .andExpect(redirectedUrl("/alerts"))
                .andExpect(flash().attribute("result", "saved"));
        mvc.perform(get("/api/v1/operations/alerts").header("Authorization", auth))
                .andExpect(jsonPath("$.settings.rules.warning").value(88))
                .andExpect(content().string(not(containsString("secret_for_testing"))));
        mvc.perform(put("/api/v1/operations/alerts")
                        .header("Authorization", auth)
                        .contentType("application/json")
                        .content("""
                {"revision":1,"chat":"-123","warning":99,"backlog":5,"staleMinutes":30,"routes":[]}
            """))
                .andExpect(jsonPath("$.rules.warning").value(99));
    }
}
