package zone.ancap.mechamises.infrastructure.admin.adapter.in;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.servlet.http.Cookie;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import org.jdbi.v3.core.Jdbi;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import zone.ancap.mechamises.infrastructure.admin.adapter.out.JdbiRememberedLogins;

@SpringBootTest
@AutoConfigureMockMvc
class StaySignedInTest {

    private static final int WEEK = 7 * 24 * 60 * 60;
    private static final Instant START = Instant.parse("2026-12-01T12:00:00Z");

    @Autowired
    private MockMvc mvc;

    @Autowired
    private Jdbi db;

    @Autowired
    private JdbiRememberedLogins logins;

    @Test
    void remembersTheBrowserForAWeekWithoutASession() throws Exception {
        Cookie token = signIn();

        assertThat(token.getMaxAge()).isEqualTo(WEEK);
        assertThat(token.isHttpOnly()).isTrue();
        assertThat(token.getAttribute("SameSite")).isEqualTo("Lax");
        mvc.perform(get("/").cookie(token)).andExpect(status().isOk());
    }

    @Test
    void storesOnlyADigestOfTheToken() throws Exception {
        Cookie token = signIn();

        List<String> stored = db.withHandle(h -> h.createQuery("SELECT digest FROM remembered_login")
                .mapTo(String.class)
                .list());
        assertThat(stored).isNotEmpty().doesNotContain(token.getValue());
    }

    @Test
    void tellsTheBrowserWhenAUseMovedTheEndOfTheWeek() throws Exception {
        Cookie token = new Cookie(StaySignedIn.COOKIE, logins.issue("tester"));
        db.useHandle(h -> h.execute("UPDATE remembered_login SET expires_at = expires_at - 3600000"));

        mvc.perform(get("/").cookie(token))
                .andExpect(status().isOk())
                .andExpect(cookie().value(StaySignedIn.COOKIE, token.getValue()))
                .andExpect(cookie().maxAge(StaySignedIn.COOKIE, WEEK));
        mvc.perform(get("/").cookie(token))
                .andExpect(status().isOk())
                .andExpect(cookie().doesNotExist(StaySignedIn.COOKIE));
    }

    @Test
    void sendsAnUnknownTokenToTheLoginPageAndForgetsIt() throws Exception {
        mvc.perform(get("/").cookie(new Cookie(StaySignedIn.COOKIE, "made-up")))
                .andExpect(redirectedUrl("/login"))
                .andExpect(cookie().maxAge(StaySignedIn.COOKIE, 0));
    }

    @Test
    void forgetsTheBrowserOnLogout() throws Exception {
        Cookie token = signIn();

        mvc.perform(post("/logout").cookie(token).with(csrf()))
                .andExpect(redirectedUrl("/login?logout"))
                .andExpect(cookie().maxAge(StaySignedIn.COOKIE, 0));

        mvc.perform(get("/").cookie(token)).andExpect(redirectedUrl("/login"));
    }

    @Test
    void replacesTheTokenWhenTheSameBrowserSignsInAgain() throws Exception {
        Cookie first = signIn();
        Cookie second = mvc.perform(formLogin().user("tester").password("correct-horse-battery"))
                .andReturn()
                .getResponse()
                .getCookie(StaySignedIn.COOKIE);
        assertThat(second.getValue()).isNotEqualTo(first.getValue());

        mvc.perform(post("/login")
                .cookie(first)
                .param("username", "tester")
                .param("password", "correct-horse-battery")
                .with(csrf()));

        mvc.perform(get("/").cookie(first)).andExpect(redirectedUrl("/login"));
        mvc.perform(get("/").cookie(second)).andExpect(status().isOk());
    }

    @Test
    void keepsARememberedBrowserAfterAWrongPassword() throws Exception {
        Cookie token = signIn();

        mvc.perform(post("/login")
                        .cookie(token)
                        .param("username", "tester")
                        .param("password", "wrong")
                        .with(csrf()))
                .andExpect(redirectedUrl("/login?error"));

        mvc.perform(get("/").cookie(token)).andExpect(status().isOk());
    }

    @Test
    void startsTheWeekAnewWithEveryUseAndEndsItExactlyAWeekAfterTheLast() {
        var clock = new MovableClock();
        var remembered = new JdbiRememberedLogins(db, clock);
        String token = remembered.issue("tester");

        clock.now = START.plus(Duration.ofDays(6));
        assertThat(remembered.renew(token)).contains(new JdbiRememberedLogins.Renewal("tester", true));

        clock.now = START.plus(Duration.ofDays(13)).minusMillis(1);
        assertThat(remembered.renew(token)).contains(new JdbiRememberedLogins.Renewal("tester", true));

        clock.now = clock.now.plus(Duration.ofDays(7));
        assertThat(remembered.renew(token)).isEmpty();
    }

    @Test
    void writesAtMostOnceAMinute() {
        var clock = new MovableClock();
        var remembered = new JdbiRememberedLogins(db, clock);
        String token = remembered.issue("tester");

        clock.now = START.plusSeconds(59);
        assertThat(remembered.renew(token)).contains(new JdbiRememberedLogins.Renewal("tester", false));
        clock.now = START.plusSeconds(60);
        assertThat(remembered.renew(token)).contains(new JdbiRememberedLogins.Renewal("tester", true));
    }

    @Test
    void clearsOutdatedTokensWhenSomeoneSignsIn() {
        var clock = new MovableClock();
        var remembered = new JdbiRememberedLogins(db, clock);
        String old = remembered.issue("tester");
        clock.now = START.plus(Duration.ofDays(7));

        remembered.issue("tester");

        int outdated = db.withHandle(h -> h.createQuery("SELECT count(*) FROM remembered_login WHERE expires_at <= ?")
                .bind(0, clock.millis())
                .mapTo(Integer.class)
                .one());
        assertThat(outdated).isZero();
        assertThat(remembered.renew(old)).isEmpty();
    }

    private Cookie signIn() throws Exception {
        return mvc.perform(formLogin().user("tester").password("correct-horse-battery"))
                .andReturn()
                .getResponse()
                .getCookie(StaySignedIn.COOKIE);
    }

    private static final class MovableClock extends Clock {
        private Instant now = START;

        @Override
        public Instant instant() {
            return now;
        }

        @Override
        public java.time.ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(java.time.ZoneId zone) {
            return this;
        }
    }
}
