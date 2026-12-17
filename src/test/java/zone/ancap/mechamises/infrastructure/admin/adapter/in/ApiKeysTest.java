package zone.ancap.mechamises.infrastructure.admin.adapter.in;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.Locale;
import java.util.Set;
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
class ApiKeysTest {
    @Autowired
    MockMvc mvc;

    @Autowired
    ManageKeys keys;

    @Test
    void uiRequiresCsrfAndNeverRevealsStoredKeys() throws Exception {
        mvc.perform(post("/keys").with(user("admin"))).andExpect(status().isForbidden());
        var result = mvc.perform(post("/keys")
                        .with(user("admin"))
                        .with(csrf())
                        .param("name", "Dashboard")
                        .param("permissions", "READ")
                        .param("expiresAt", "2099-01-01"))
                .andExpect(redirectedUrl("/keys"))
                .andReturn();
        var secret = (String) result.getFlashMap().get("issued");
        assertThat(secret).startsWith("mm_");
        mvc.perform(get("/keys").locale(Locale.GERMAN).with(user("admin")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Dashboard")))
                .andExpect(content().string(not(containsString(secret))));
    }

    @Test
    void apiRejectsMissingInvalidAndInsufficientKeys() throws Exception {
        mvc.perform(get("/api/v1/keys")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/keys").header("Authorization", "Bearer invalid"))
                .andExpect(status().isUnauthorized());
        String auth = bearer(Permission.READ);
        mvc.perform(get("/api/v1/keys").header("Authorization", auth)).andExpect(status().isForbidden());
        mvc.perform(post("/api/v1/models").header("Authorization", auth)).andExpect(status().isForbidden());
        mvc.perform(post("/api/v1/drafts/42/post").header("Authorization", bearer(Permission.REVIEW)))
                .andExpect(status().isForbidden());
    }

    @Test
    void keyManagerCanOnlyDelegateWithinItsScope() throws Exception {
        String auth = bearer(Permission.KEYS, Permission.READ);
        String expiry = Instant.now().plusSeconds(1200).toString();
        String request = """
            {"name":"Child","expiresAt":"%s"}
            """.formatted(expiry);
        mvc.perform(post("/api/v1/keys")
                        .header("Authorization", auth)
                        .contentType("application/json")
                        .content(request.replace("Child\",", "Child\",\"permissions\":[\"PUBLISH\"],")))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/v1/keys")
                        .header("Authorization", auth)
                        .contentType("application/json")
                        .content(request))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.key.name").value("Child"))
                .andExpect(jsonPath("$.secret").isString());
        mvc.perform(get("/api/v1/keys").header("Authorization", auth))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("secret"))))
                .andExpect(content().string(not(containsString("digest"))));
    }

    @Test
    void revokedKeysAreRejectedOnTheNextRequest() throws Exception {
        var key = keys.create(
                Actor.operator("admin"),
                "temp",
                Set.of(Permission.KEYS),
                Instant.now().plusSeconds(3600));
        String auth = "Bearer " + key.secret();
        mvc.perform(delete("/api/v1/keys/" + key.key().id()).header("Authorization", auth))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/keys").header("Authorization", auth)).andExpect(status().isUnauthorized());
    }

    @Test
    void settingsAndPersonaRespectScopesAndValidation() throws Exception {
        String auth = bearer(Permission.CONFIGURE, Permission.READ);
        mvc.perform(get("/api/v1/settings").header("Authorization", auth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.MOST_TRIES").isNumber());
        mvc.perform(post("/api/v1/settings")
                        .header("Authorization", auth)
                        .contentType("application/json")
                        .content("{\"MOST_TRIES\":0}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/v1/persona")
                        .header("Authorization", auth)
                        .contentType("application/json")
                        .content("{\"PERSONA\":\"   \"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/v1/persona").header("Authorization", auth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.RULES").isString());
        mvc.perform(get("/api/v1/x/status").header("Authorization", auth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.configured").value(true));
        mvc.perform(post("/api/v1/x/disconnect").header("Authorization", auth)).andExpect(status().isForbidden());
    }

    private String bearer(Permission... permissions) {
        return "Bearer "
                + keys.create(
                                Actor.operator("admin"),
                                "Manager",
                                Set.of(permissions),
                                Instant.now().plusSeconds(3600))
                        .secret();
    }
}
