package zone.ancap.mechamises.infrastructure.admin.adapter.in;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.util.Locale;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class ThemeTest {
    @Autowired
    MockMvc mvc;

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
