package zone.ancap.mechamises.infrastructure.admin.adapter.in;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.unauthenticated;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Locale;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.RequestBuilder;

@SpringBootTest
@AutoConfigureMockMvc
class LoginTest {

    @Autowired
    private MockMvc mvc;

    @Test
    void sendsStrangersToTheLoginPage() throws Exception {
        mvc.perform(get("/")).andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/login"));
        mvc.perform(get("/actuator/env")).andExpect(redirectedUrl("/login"));
    }

    @Test
    void showsTheLoginPageInTheLanguageOfTheBrowser() throws Exception {
        mvc.perform(get("/login").locale(Locale.ENGLISH)).andExpect(content().string(containsString("Password")));
        mvc.perform(get("/login").locale(Locale.GERMANY)).andExpect(content().string(containsString("Passwort")));
        mvc.perform(get("/login").locale(Locale.FRENCH)).andExpect(content().string(containsString("Password")));
    }

    @Test
    void letsTheFirstAccountIn() throws Exception {
        mvc.perform(formLogin().user("tester").password("correct-horse-battery"))
                .andExpect(authenticated().withUsername("tester"))
                .andExpect(redirectedUrl("/"));
    }

    @Test
    void skipsErrorPagesButKeepsTheRequestedPageAfterSignIn() throws Exception {
        signInAfter("/error", "/mecha_mises/");
        signInAfter("/drafts", "http://localhost/mecha_mises/drafts?continue");
    }

    private void signInAfter(String path, String target) throws Exception {
        MockHttpSession session = new MockHttpSession();
        mvc.perform(get("/mecha_mises" + path).contextPath("/mecha_mises").session(session))
                .andExpect(status().is3xxRedirection());
        mvc.perform(post("/mecha_mises/login")
                        .contextPath("/mecha_mises")
                        .session(session)
                        .param("username", "tester")
                        .param("password", "correct-horse-battery")
                        .with(csrf()))
                .andExpect(authenticated())
                .andExpect(redirectedUrl(target));
    }

    @Test
    void rejectsAWrongPasswordWithAMessage() throws Exception {
        mvc.perform(formLogin().user("tester").password("wrong"))
                .andExpect(unauthenticated())
                .andExpect(redirectedUrl("/login?error"));
        mvc.perform(get("/login?error").locale(Locale.ENGLISH))
                .andExpect(content().string(containsString("Wrong username or password")));
    }

    @Test
    void makesAStrangerWaitAfterTooManyWrongPasswordsEvenWithTheRightOne() throws Exception {
        for (int i = 0; i < 3; i++) {
            mvc.perform(loginFrom("203.0.113.7", "wrong")).andExpect(redirectedUrl("/login?error"));
        }

        mvc.perform(loginFrom("203.0.113.7", "correct-horse-battery"))
                .andExpect(unauthenticated())
                .andExpect(redirectedUrl("/login?wait"));
        mvc.perform(loginFrom("203.0.113.8", "correct-horse-battery"))
                .andExpect(authenticated().withUsername("tester"));
        mvc.perform(get("/login?wait").locale(Locale.ENGLISH))
                .andExpect(content().string(containsString("Too many")));
    }

    private static RequestBuilder loginFrom(String address, String password) {
        return post("/login")
                .param("username", "tester")
                .param("password", password)
                .with(csrf())
                .with(request -> {
                    request.setRemoteAddr(address);
                    return request;
                });
    }

    @Test
    void greetsTheOperatorAndLetsThemLogOut() throws Exception {
        mvc.perform(get("/").with(user("tester")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("tester")));
        mvc.perform(post("/logout").with(user("tester")).with(csrf()))
                .andExpect(unauthenticated())
                .andExpect(redirectedUrl("/login?logout"));
    }

    @Test
    void refusesFormsThatDoNotComeFromOurOwnPages() throws Exception {
        mvc.perform(post("/logout").with(user("tester"))).andExpect(status().isForbidden());
    }
}
