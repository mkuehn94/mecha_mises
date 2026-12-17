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

import java.time.Duration;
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
import zone.ancap.mechamises.application.answering.service.AnsweringSettings;
import zone.ancap.mechamises.domain.answering.Triage;

/** The operator changes how the bot answers, from the form to the settings in force. */
@SpringBootTest
@AutoConfigureMockMvc
class AnsweringSettingsPageTest {

    private static final AnsweringSettings DEFAULTS =
            new AnsweringSettings(new Triage(3, 2000), 300, 280, 3, Duration.ofHours(48));

    @Autowired
    private MockMvc mvc;

    @Autowired
    private AnsweringSettings.Provider settings;

    @Autowired
    private Jdbi jdbi;

    @BeforeEach
    void forgetChanges() {
        jdbi.useHandle(handle -> handle.execute("DELETE FROM answering_setting_change"));
    }

    @Test
    void startsWithTheValuesFromTheConfiguration() throws Exception {
        assertThat(settings.current()).isEqualTo(DEFAULTS);

        showPage().andExpect(content().string(containsString("value=\"2000\"")));
    }

    @Test
    void appliesAChangeAtOnceAndShowsWhoMadeIt() throws Exception {
        save("5").andExpect(redirectedUrl("/settings"));

        assertThat(settings.current())
                .isEqualTo(new AnsweringSettings(new Triage(3, 2000), 300, 280, 5, Duration.ofHours(48)));
        showPage().andExpect(content().string(containsString("tester")));
    }

    @Test
    void recordsOnlyWhatReallyChanged() throws Exception {
        save("5");
        save("5");
        save("3");

        List<String> changes = jdbi.withHandle(handle -> handle.createQuery(
                        "SELECT name || '=' || value || ' ' || changed_by FROM answering_setting_change ORDER BY id")
                .mapTo(String.class)
                .list());
        assertThat(changes).containsExactly("MOST_TRIES=5 tester", "MOST_TRIES=3 tester");
    }

    @Test
    void refusesValuesThatMakeNoSenseAndChangesNothing() throws Exception {
        for (String nonsense : new String[] {"0", "-1", "1000", "abc", ""}) {
            save(nonsense)
                    .andExpect(status().isBadRequest())
                    .andExpect(content().string(containsString("role=\"alert\"")));
        }

        assertThat(settings.current()).isEqualTo(DEFAULTS);
    }

    @Test
    void isOnlyForOperators() throws Exception {
        mvc.perform(get("/settings")).andExpect(redirectedUrl("/login"));
        mvc.perform(post("/settings").with(csrf())).andExpect(redirectedUrl("/login"));
    }

    @Test
    void speaksGerman() throws Exception {
        mvc.perform(get("/settings").with(user("tester")).locale(Locale.GERMAN))
                .andExpect(content().string(containsString("Speichern")))
                .andExpect(content().string(not(containsString("Save"))));
    }

    private ResultActions showPage() throws Exception {
        return mvc.perform(get("/settings").with(user("tester")).locale(Locale.ENGLISH))
                .andExpect(status().isOk());
    }

    private ResultActions save(String mostTries) throws Exception {
        return mvc.perform(post("/settings")
                .with(user("tester"))
                .with(csrf())
                .param("FEWEST_WORDS", "3")
                .param("MOST_CHARACTERS", "2000")
                .param("OPENING_LENGTH", "300")
                .param("MAX_REPLY_LENGTH", "280")
                .param("REVIEW_HOURS", "48")
                .param("MOST_TRIES", mostTries));
    }
}
