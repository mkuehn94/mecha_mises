package zone.ancap.mechamises.infrastructure.admin.adapter.in;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class ActionLogTest {
    @Autowired
    MockMvc mvc;

    @Autowired
    ActionLog log;

    @Test
    void logsTheAuthenticatedWriteWithoutInputs() throws Exception {
        mvc.perform(post("/theme")
                        .with(user("admin"))
                        .with(csrf())
                        .param("theme", "night")
                        .param("token", "must-not-appear"))
                .andExpect(status().is3xxRedirection());
        var action = log.recent(1).getFirst();
        assertThat(action.route()).isEqualTo("/theme");
        assertThat(action.actor()).isEqualTo("admin");
        assertThat(action.status()).isBetween(300, 399);
        assertThat(action.toString()).doesNotContain("must-not-appear");
        mvc.perform(get("/audit").with(user("admin")))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("POST /theme")));
        assertThat(log.recent(1).getFirst()).isEqualTo(action);
    }
}
