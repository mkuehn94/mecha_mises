package zone.ancap.mechamises.infrastructure.answering.adapter.in;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@DirtiesContext
class OperationsTest {
    @Autowired
    MockMvc mvc;

    @Test
    void controlsWorkWithoutJavaScript() throws Exception {
        mvc.perform(get("/operations").with(user("admin")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("maxAgeHours")));
        mvc.perform(post("/operations")
                        .with(user("admin"))
                        .with(csrf())
                        .param("account", "")
                        .param("version", "0")
                        .param("automatic", "false")
                        .param("polling", "false")
                        .param("stopped", "true")
                        .param("intervalSeconds", "60")
                        .param("maxPauseSeconds", "3600")
                        .param("pageSize", "100")
                        .param("maxAgeHours", "24")
                        .param("checkPages", "5")
                        .param("pagesPerRound", "5"))
                .andExpect(status().is3xxRedirection());
        mvc.perform(get("/").with(user("admin"))).andExpect(content().string(containsString("Emergency stop")));
    }
}
