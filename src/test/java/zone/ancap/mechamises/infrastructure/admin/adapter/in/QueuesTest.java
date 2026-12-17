package zone.ancap.mechamises.infrastructure.admin.adapter.in;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import org.jdbi.v3.core.Jdbi;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@DirtiesContext
class QueuesTest {
    @Autowired
    MockMvc mvc;

    @Autowired
    Jdbi db;

    @Test
    void linksToSixEnlargedChartsAndRejectsOversizedPeriods() throws Exception {
        mvc.perform(get("/?days=7").with(user("admin")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("/stats/mentions?days=7")));
        for (String name : java.util.List.of("mentions", "queues", "latency", "answers", "wiki", "costs")) {
            mvc.perform(get("/stats/" + name).with(user("admin")))
                    .andExpect(status().isOk())
                    .andExpect(content().string(containsString("<svg")))
                    .andExpect(content().string(containsString("/queues?from=")));
        }
        mvc.perform(get("/?start=2025-01-01&end=2025-12-31").with(user("admin")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void displaysAPollAndItsRunningStepWithoutScripts() throws Exception {
        db.useHandle(h -> {
            h.execute(
                    "INSERT INTO poll_run(id,x_account_id,started_at,pages,fetched,inserted) VALUES (4321,'',100,1,1,1)");
            h.execute("""
                INSERT INTO mention(x_account_id,id,author_id,text,language,addresses_bot,received_at,poll_id)
                VALUES ('','8080','42','One <tag>','ENGLISH',1,101,4321)
            """);
            h.execute("""
                INSERT INTO processing_step (x_account_id,mention_id,name,started_at,status,attempt)
                VALUES ('','8080','wiki',102,'running',1)
            """);
        });
        mvc.perform(get("/").with(user("admin")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("/queues?poll=4321")))
                .andExpect(content().string(containsString("One &lt;tag&gt;")));
        mvc.perform(get("/queues").with(user("admin")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("/queues/8080")));
        mvc.perform(get("/queues?queue=working&author=42&poll=4321").with(user("admin")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("/queues/8080")));
        mvc.perform(get("/queues/8080").with(user("admin")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("wiki")));
        mvc.perform(get("/queues/missing").with(user("admin"))).andExpect(status().isNotFound());
    }
}
