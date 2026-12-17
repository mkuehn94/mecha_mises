package zone.ancap.mechamises.infrastructure.inference.adapter.in;

import static org.assertj.core.api.Assertions.*;
import static org.hamcrest.Matchers.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.util.Locale;
import org.jdbi.v3.core.Jdbi;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import zone.ancap.mechamises.infrastructure.inference.adapter.out.JdbiProviderSettings;
import zone.ancap.mechamises.infrastructure.inference.config.InferenceProperties;

@SpringBootTest(properties = "mecha-mises.x.token-encryption-key=0123456789abcdef0123456789abcdef")
@AutoConfigureMockMvc
class ProviderControllerTest {
    @Autowired
    MockMvc mvc;

    @Autowired
    ProviderController controller;

    @Autowired
    Jdbi db;

    @Autowired
    InferenceProperties defaults;

    @Autowired
    JdbiProviderSettings provider;

    @Test
    void switchesProvidersWithoutExposingOrForwardingKeys() throws Exception {
        String page = "/models/provider";
        String path = "/api/v1/models/provider";
        mvc.perform(get(path)).andExpect(status().isUnauthorized());
        mvc.perform(get(page).with(user("admin")).locale(Locale.GERMAN))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("LLM-Anbieter")));
        mvc.perform(post(page)
                        .with(user("admin"))
                        .with(csrf())
                        .param("baseUrl", "https://example.test/v1")
                        .param("version", "0")
                        .param("apiKey", "test-secret")
                        .param("timeoutSeconds", "20"))
                .andExpect(redirectedUrl(page + "?saved"));
        assertThat(provider.properties().apiKey()).isEqualTo("test-secret");
        var reloaded = new JdbiProviderSettings(db, defaults, "0123456789abcdef0123456789abcdef");
        assertThat(reloaded.properties()).isEqualTo(provider.properties());
        db.useHandle(h -> assertThat(h.createQuery("SELECT encrypted_key FROM inference_connection")
                        .mapTo(String.class)
                        .one())
                .doesNotContain("test-secret"));
        mvc.perform(get(page).with(user("admin"))).andExpect(content().string(not(containsString("test-secret"))));
        var api = MockMvcBuilders.standaloneSetup(controller).build();
        api.perform(get(path))
                .andExpect(jsonPath("$.configured").value(true))
                .andExpect(jsonPath("$.apiKey").doesNotExist());
        String change = """
            {"baseUrl":"https://other.test/v1","version":1,"timeoutSeconds":25,"clearKey":false}
            """;
        api.perform(put(path)
                        .principal(() -> "key")
                        .contentType("application/json")
                        .content(change))
                .andExpect(status().isBadRequest());
        api.perform(put(path)
                        .principal(() -> "key")
                        .contentType("application/json")
                        .content(change.replace("other", "example")))
                .andExpect(status().isOk());
        assertThat(provider.properties().apiKey()).isEqualTo("test-secret");
        api.perform(put(path)
                        .principal(() -> "key")
                        .contentType("application/json")
                        .content(change))
                .andExpect(status().isConflict());
        mvc.perform(post(page)
                        .with(user("admin"))
                        .with(csrf())
                        .param("baseUrl", "https://other.test/v1")
                        .param("version", "2")
                        .param("clearKey", "true")
                        .param("timeoutSeconds", "25"))
                .andExpect(redirectedUrl(page + "?saved"));
        assertThat(provider.properties().apiKey()).isEmpty();
    }
}
