package zone.ancap.mechamises.infrastructure.answering.adapter.out;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.time.*;
import java.util.Optional;
import org.jdbi.v3.core.Jdbi;
import org.junit.jupiter.api.*;
import zone.ancap.mechamises.application.answering.service.PostingRefusedException;
import zone.ancap.mechamises.domain.answering.*;
import zone.ancap.mechamises.infrastructure.config.TestDatabase;

class LiveDeliveryTest {
    private final Jdbi db = TestDatabase.create();
    private final Clock clock = Clock.fixed(Instant.parse("2026-12-17T15:00:00Z"), ZoneOffset.UTC);
    private final XReplies x = mock();
    private final JdbiOperations ops = new JdbiOperations(db, true, Duration.ofMinutes(1), Duration.ofHours(1));
    private final LiveDelivery live = new LiveDelivery(x, ops, db, clock, new JdbiSteps(db, clock));
    private final ReplyText text = new ReplyText("Test");
    private final PostId id = new PostId("100");

    @BeforeEach
    void setup() {
        db.useHandle(h -> h.execute("INSERT INTO x_connection VALUES (1,'71','u','a','b',1,1)"));
        new JdbiInbox(db, clock).addAll(java.util.List.of(mention("100", "Hi")));
        db.useHandle(h -> h.execute("UPDATE mention SET created_at=?", clock.millis() - 86400000 + 1));
    }

    private Mention mention(String id, String question) {
        return new Mention(
                new PostId(id), new AuthorId("42"), new PostText(question), Language.ENGLISH, Optional.empty(), true);
    }

    @Test
    void checksExistenceAndPublishesBeforeDeadline() {
        when(x.originalExists(id)).thenReturn(true);
        live.publish(id, text);
        verify(x).publish(id, text);
        assertThat(trace()).isEqualTo("publish:done");
    }

    private String trace() {
        return db.withHandle(h -> h.createQuery("SELECT name||':'||status FROM processing_step WHERE mention_id='100'")
                .mapTo(String.class)
                .one());
    }

    @Test
    void checksOnlyOnceOnRetry() {
        when(x.originalExists(id)).thenReturn(true);
        live.retry(id, text);
        verify(x).findReplyTo(id, text);
        verify(x).publish(id, text);
    }

    @Test
    void rejectsAtExactlyOneDay() {
        db.useHandle(h -> h.execute("UPDATE mention SET created_at=created_at-1"));
        refuse();
        verifyNoInteractions(x);
        assertThat(trace()).isEqualTo("publish:failed");
    }

    @Test
    void optOutAppliesToEarlierDrafts() {
        new JdbiInbox(db, clock).addAll(java.util.List.of(mention("101", "@mecha_mises STOP")));
        refuse();
        verifyNoInteractions(x);
        assertThat(trace()).isEqualTo("publish:failed");
    }

    @Test
    void stopDuringOriginalLookupBlocksPost() {
        when(x.originalExists(id)).thenAnswer(call -> {
            ops.stop("tester");
            return true;
        });
        refuse();
        verify(x, never()).publish(any(), any());
    }

    @Test
    void manualModeTakesEffectImmediately() {
        LiveDelivery.automatically(0, this::refuse);
        verifyNoInteractions(x);
        assertThat(trace()).isEqualTo("publish:failed");
    }

    private void refuse() {
        assertThatThrownBy(() -> live.publish(id, text)).isInstanceOf(PostingRefusedException.class);
    }
}
