package zone.ancap.mechamises.infrastructure.answering.adapter.in;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.util.List;
import java.util.Locale;
import org.jdbi.v3.core.Jdbi;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import zone.ancap.mechamises.application.inference.port.out.ModelCatalog;
import zone.ancap.mechamises.application.inference.service.ModelUnavailableException;
import zone.ancap.mechamises.infrastructure.answering.adapter.out.ModelSettings;

@SpringBootTest
@AutoConfigureMockMvc
class ModelSelectionTest {
    @Autowired
    MockMvc mvc;

    @Autowired
    ModelController controller;

    @Autowired
    Jdbi db;

    @Autowired
    ModelSettings.Provider jobs;

    @MockitoBean
    ModelCatalog catalog;

    @BeforeEach
    void clear() {
        db.useHandle(handle -> handle.execute("DELETE FROM model_assignment"));
        when(catalog.fetch()).thenReturn(List.of("a", "b", "c", "d"));
    }

    @Test
    void savesAllFourJobsAndWarnsAboutAnOutage() throws Exception {
        mvc.perform(get("/models").with(user("admin")).locale(Locale.GERMAN))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Grenzfallprüfung")));
        mvc.perform(post("/models")
                        .with(user("admin"))
                        .with(csrf())
                        .param("version", "0")
                        .param("classification", "a")
                        .param("searchTerms", "b")
                        .param("reply", "c")
                        .param("review", "d"))
                .andExpect(redirectedUrl("/models?saved"));
        var model = jobs.current();
        assertThat(model.classification().model()).isEqualTo("a");
        assertThat(model.searchTerms().model()).isEqualTo("b");
        assertThat(model.reply().model()).isEqualTo("c");
        when(catalog.fetch()).thenThrow(new ModelUnavailableException("offline"));
        mvc.perform(get("/models").with(user("admin")).locale(Locale.ENGLISH))
                .andExpect(content().string(containsString("Unavailable")))
                .andExpect(content().string(containsString("value=\"d\" selected")));
    }

    @Test
    void apiReportsMissingModelsAndRejectsConcurrentUpdates() throws Exception {
        var api = MockMvcBuilders.standaloneSetup(controller).build();
        api.perform(get("/api/v1/models")).andExpect(jsonPath("$.ids[0]").value("a"));
        String body = """
            {"version":0,"models":{"classification":"a","searchTerms":"b","reply":"c","review":"d"}}
            """;
        api.perform(post("/api/v1/models")
                        .principal(() -> "key")
                        .contentType("application/json")
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.models.review").value("d"));
        api.perform(post("/api/v1/models")
                        .principal(() -> "key")
                        .contentType("application/json")
                        .content(body))
                .andExpect(status().isConflict());
    }
}
