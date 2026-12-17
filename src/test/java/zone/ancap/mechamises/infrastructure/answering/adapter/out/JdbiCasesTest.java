package zone.ancap.mechamises.infrastructure.answering.adapter.out;

import static org.assertj.core.api.Assertions.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.Test;
import zone.ancap.mechamises.domain.answering.*;
import zone.ancap.mechamises.domain.answering.ReviewCase.*;
import zone.ancap.mechamises.infrastructure.config.TestDatabase;

class JdbiCasesTest {
    @Test
    void manualTakeoverPreventsTheDelayedModelFromOverwritingAReview() {
        var db = TestDatabase.create();
        db.useHandle(h -> {
            h.execute(
                    "INSERT INTO mention(x_account_id,id,author_id,text,language,addresses_bot,received_at) VALUES ('','1','9','Text','ENGLISH',1,1)");
            h.execute("INSERT INTO ignored_mention VALUES ('','1','9','NO_SOURCE_FOUND','detail',10)");
        });
        var cases = new JdbiCases(db, new JdbiDrafts(db));
        var flagged = cases.open().getFirst();
        assertThat(cases.policy(flagged.reason()).useModel()).isFalse();
        var policy = new Policy("", flagged.reason(), 0, true, false, BigDecimal.ONE, "Review", Instant.EPOCH);
        cases.configure(policy, "operator");
        assertThat(cases.policy(flagged.reason()).version()).isOne();
        assertThatThrownBy(() -> cases.configure(policy, "operator"))
                .isInstanceOf(ConcurrentModificationException.class);
        cases.transition(flagged, event(1, Owner.MODEL), null);
        var running = cases.get("1");
        cases.transition(running, event(2, Owner.HUMAN), null);
        assertThatThrownBy(() -> cases.transition(running, event(2, Owner.DRAFT), null))
                .isInstanceOf(ConcurrentModificationException.class);
        var draft = Draft.write(
                new DraftId(UUID.randomUUID()), new PostId("1"), new ReplyText("Review"), List.of(), Instant.EPOCH);
        cases.transition(cases.get("1"), event(3, Owner.DRAFT), draft);
        assertThat(cases.open()).isEmpty();
        assertThat(cases.history("1")).hasSize(3);
        assertThat(new JdbiDrafts(db).open()).containsExactly(draft);
    }

    private Event event(int revision, Owner owner) {
        return new Event(revision, owner, "text", "review", "source", "ok", BigDecimal.ZERO, "admin", Instant.now());
    }
}
