package zone.ancap.mechamises.infrastructure.answering.adapter.in;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Locale;
import org.jdbi.v3.core.Jdbi;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import zone.ancap.mechamises.infrastructure.answering.adapter.out.ModelSettings;

/** The operator changes who the bot is, from the form to the instructions that the model gets. */
@SpringBootTest
@AutoConfigureMockMvc
class PersonaPageTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ModelSettings.Provider models;

    @Autowired
    private Jdbi jdbi;

    @BeforeEach
    void forgetChanges() {
        jdbi.useHandle(handle -> handle.execute("DELETE FROM reply_prompt_change"));
    }

    @Test
    void startsWithTheTextsFromTheConfiguration() throws Exception {
        assertThat(instructions()).startsWith("You are Mecha Mises").contains("IGNORE");

        showPage().andExpect(content().string(containsString("You are Mecha Mises")));
    }

    @Test
    void appliesAChangeAtOnceAndShowsWhoMadeIt() throws Exception {
        save("You are a pirate.", "Write IGNORE if in doubt.").andExpect(redirectedUrl("/persona"));

        assertThat(instructions()).isEqualTo("You are a pirate.\n\nWrite IGNORE if in doubt.");
        showPage().andExpect(content().string(containsString("tester")));
    }

    @Test
    void offersTheOriginalTextOnceItWasChanged() throws Exception {
        showPage().andExpect(content().string(not(containsString("<details>"))));

        save("You are a pirate.", "Write IGNORE if in doubt.");

        showPage()
                .andExpect(content().string(containsString("<details>")))
                .andExpect(content().string(containsString("You are Mecha Mises")));
    }

    /** Browsers send line breaks as CR LF, whatever they were before. */
    @Test
    void recordsOnlyWhatReallyChanged() throws Exception {
        save("Line one\r\nLine two\r\n", "Rules");
        save("Line one\nLine two", "Rules");
        save("Line one\r\nLine two", "Other rules");

        List<String> changes = jdbi.withHandle(handle -> handle.createQuery(
                        "SELECT name || '=' || text || ' ' || changed_by FROM reply_prompt_change ORDER BY id")
                .mapTo(String.class)
                .list());
        assertThat(changes)
                .containsExactly("PERSONA=Line one\nLine two tester", "RULES=Rules tester", "RULES=Other rules tester");
    }

    @Test
    void refusesAnEmptyOrEndlessTextAndKeepsWhatWasTyped() throws Exception {
        String before = instructions();

        for (String nonsense : new String[] {"", "  \r\n ", "x".repeat(10_001)}) {
            save(nonsense, "My new rules")
                    .andExpect(status().isBadRequest())
                    .andExpect(content().string(containsString("role=\"alert\"")))
                    .andExpect(content().string(containsString("My new rules")));
        }

        assertThat(instructions()).isEqualTo(before);
    }

    @Test
    void showsMarkupAsText() throws Exception {
        save("</textarea><script>alert(1)</script>", "Rules");

        showPage().andExpect(content().string(not(containsString("<script>"))));
    }

    @Test
    void isOnlyForOperators() throws Exception {
        mvc.perform(get("/persona")).andExpect(redirectedUrl("/login"));
        mvc.perform(post("/persona").with(csrf())).andExpect(redirectedUrl("/login"));
    }

    @Test
    void speaksGerman() throws Exception {
        mvc.perform(get("/persona").with(user("tester")).locale(Locale.GERMAN))
                .andExpect(content().string(containsString("Speichern")))
                .andExpect(content().string(not(containsString("Save"))));
    }

    private String instructions() {
        return models.current().reply().instructions();
    }

    private ResultActions showPage() throws Exception {
        return mvc.perform(get("/persona").with(user("tester")).locale(Locale.ENGLISH))
                .andExpect(status().isOk());
    }

    private ResultActions save(String persona, String rules) throws Exception {
        return mvc.perform(post("/persona")
                .with(user("tester"))
                .with(csrf())
                .param("PERSONA", persona)
                .param("RULES", rules));
    }
}
