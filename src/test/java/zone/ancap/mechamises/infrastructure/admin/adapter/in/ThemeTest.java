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
class ThemeTest {
    @Autowired
    MockMvc mvc;

    @Autowired
    ManageKeys keys;

    @Test
    void appliesApiThemeToTheOwnerOfTheKey() throws Exception {
        String token = "Bearer "
                + keys.create(
                                ManageKeys.Actor.operator("carol"),
                                "Preferences",
                                Set.of(Permission.READ, Permission.CONFIGURE),
                                Instant.now().plusSeconds(120))
                        .secret();
        mvc.perform(put("/api/v1/theme")
                        .header("Authorization", token)
                        .contentType("application/json")
                        .content("{\"theme\":\"day\"}"))
                .andExpect(status().isOk());
        mvc.perform(get("/api/v1/theme").header("Authorization", token))
                .andExpect(jsonPath("$.theme").value("day"));
        mvc.perform(get("/").with(user("carol"))).andExpect(content().string(containsString("data-theme=\"day\"")));
    }

    @Test
    void rendersTheSavedThemeOnEachPageBeforeScriptsRun() throws Exception {
        mvc.perform(post("/theme").with(user("alice")).with(csrf()).param("theme", "night"))
                .andExpect(redirectedUrl("/"));
        mvc.perform(get("/settings").with(user("alice")).locale(Locale.GERMAN))
                .andExpect(content().string(containsString("data-theme=\"night\"")))
                .andExpect(content().string(containsString("Nacht")));
        mvc.perform(get("/").with(user("bob"))).andExpect(content().string(containsString("data-theme=\"system\"")));
        mvc.perform(post("/theme").with(user("alice")).with(csrf()).param("theme", "unknown"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/theme").with(user("alice")).param("theme", "day")).andExpect(status().isForbidden());
    }
}
