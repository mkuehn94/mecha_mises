package zone.ancap.mechamises.infrastructure.admin.config;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.time.*;
import org.jdbi.v3.core.Jdbi;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(properties = "ADMIN_TOTP_SECRET=GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ")
@AutoConfigureMockMvc
class SecondFactorTest {
    @Autowired
    MockMvc mvc;

    @Autowired
    Jdbi db;

    @Autowired
    SecondFactor factor;

    @Test
    void matchesStandardVectorAndRejectsReplayAcrossRestart() {
        Clock clock = Clock.fixed(Instant.ofEpochSecond(59), ZoneOffset.UTC);
        String seed = "GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ";
        var first = new SecondFactor(seed, db, clock);
        first.verify("vector", "287082");
        assertThatThrownBy(() -> new SecondFactor(seed, db, clock).verify("vector", "287082"))
                .isInstanceOf(BadCredentialsException.class);
        assertThatThrownBy(() -> new SecondFactor("broken", db, clock)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void requiresBothFactorsBeforeIssuingSession() throws Exception {
        mvc.perform(get("/login")).andExpect(content().string(org.hamcrest.Matchers.containsString("name=\"code\"")));
        login("").andExpect(unauthenticated());
        String code = factor.generate(Instant.now().getEpochSecond() / 30);
        login(code).andExpect(authenticated());
        login(code).andExpect(unauthenticated());
    }

    private org.springframework.test.web.servlet.ResultActions login(String code) throws Exception {
        return mvc.perform(post("/login")
                .with(csrf())
                .param("username", "tester")
                .param("password", "correct-horse-battery")
                .param("code", code));
    }
}
