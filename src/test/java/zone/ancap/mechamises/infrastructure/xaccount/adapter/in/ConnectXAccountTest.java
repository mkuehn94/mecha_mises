package zone.ancap.mechamises.infrastructure.xaccount.adapter.in;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.Mockito.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.net.URI;
import java.time.Instant;
import java.util.Locale;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import zone.ancap.mechamises.application.xaccount.port.out.Connections;
import zone.ancap.mechamises.application.xaccount.port.out.XSignIn;
import zone.ancap.mechamises.application.xaccount.service.XRefusedException;
import zone.ancap.mechamises.application.xaccount.service.XUnavailableException;
import zone.ancap.mechamises.domain.xaccount.SignInAttempt;
import zone.ancap.mechamises.domain.xaccount.XAccount;
import zone.ancap.mechamises.domain.xaccount.XTokens;

/** The operator's way through the sign-in, from the button to the connected account. */
@SpringBootTest
@AutoConfigureMockMvc
class ConnectXAccountTest {

    private static final SignInAttempt ATTEMPT =
            new SignInAttempt(URI.create("https://x.com/i/oauth2/authorize?a=b%20c"), "the-state", "the-verifier");
    private static final XTokens TOKENS = new XTokens("a", "r", Instant.parse("2030-01-01T00:00:00Z"));
    private static final XAccount BOT = new XAccount("42", "mecha_mises");

    @Autowired
    private MockMvc mvc;

    @Autowired
    private Connections connections;

    @MockitoBean
    private XSignIn signIn;

    private final MockHttpSession session = new MockHttpSession();

    @BeforeEach
    void prepare() {
        connections.disconnect();
        when(signIn.begin()).thenReturn(ATTEMPT);
        when(signIn.redeem("the-code", "the-verifier")).thenReturn(TOKENS);
        when(signIn.accountOf(TOKENS)).thenReturn(BOT);
    }

    @Test
    void connectsTheAccountThatGavePermission() throws Exception {
        startSignIn();
        returnFromX("code=the-code&state=the-state", "connected");

        assertThat(connections.account()).contains(BOT);
        assertThat(connections.tokens()).contains(TOKENS);
        assertThat(connections.connectedSince()).isPresent();
        mvc.perform(get("/").with(user("tester")).locale(Locale.ENGLISH))
                .andExpect(content().string(containsString("@mecha_mises")));
    }

    @Test
    void rejectsAnAnswerThatDoesNotBelongToTheAttempt() throws Exception {
        startSignIn();
        returnFromX("code=the-code&state=forged", "expired");

        verify(signIn, never()).redeem(any(), any());
        assertThat(connections.account()).isEmpty();
    }

    @Test
    void acceptsEachAttemptOnlyOnce() throws Exception {
        startSignIn();
        returnFromX("code=the-code&state=the-state", "connected");
        returnFromX("code=the-code&state=the-state", "expired");
    }

    @Test
    void explainsWhyTheSignInFailed() throws Exception {
        startSignIn();
        returnFromX("error=access_denied&state=the-state", "denied");

        when(signIn.accountOf(TOKENS)).thenThrow(new XRefusedException("no credits", null));
        startSignIn();
        returnFromX("code=the-code&state=the-state", "refused");

        when(signIn.redeem("the-code", "the-verifier")).thenThrow(new XUnavailableException("down", null));
        startSignIn();
        returnFromX("code=the-code&state=the-state", "unavailable");

        assertThat(connections.account()).isEmpty();
    }

    @Test
    void disconnects() throws Exception {
        connections.connect(BOT, TOKENS, Instant.parse("2026-12-17T10:00:00Z"));

        mvc.perform(post("/x/disconnect").with(user("tester")).with(csrf())).andExpect(redirectedUrl("/"));

        assertThat(connections.account()).isEmpty();
    }

    @Test
    void isOnlyForOperators() throws Exception {
        mvc.perform(post("/x/connect").with(csrf())).andExpect(redirectedUrl("/login"));
        mvc.perform(get("/x/callback?code=the-code&state=the-state")).andExpect(redirectedUrl("/login"));
    }

    private void startSignIn() throws Exception {
        mvc.perform(post("/x/connect").session(session).with(user("tester")).with(csrf()))
                .andExpect(redirectedUrl(ATTEMPT.url().toString()));
    }

    private void returnFromX(String query, String expectedResult) throws Exception {
        mvc.perform(get(URI.create("/x/callback?" + query)).session(session).with(user("tester")))
                .andExpect(redirectedUrl("/"))
                .andExpect(flash().attribute("xResult", expectedResult));
        mvc.perform(get("/").with(user("tester")).flashAttr("xResult", expectedResult))
                .andExpect(status().isOk());
    }
}
