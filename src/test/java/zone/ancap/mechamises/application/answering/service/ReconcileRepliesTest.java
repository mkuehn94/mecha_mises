package zone.ancap.mechamises.application.answering.service;

import static org.assertj.core.api.Assertions.*;

import java.time.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import zone.ancap.mechamises.application.answering.port.out.ReplyChecks;
import zone.ancap.mechamises.domain.answering.*;

class ReconcileRepliesTest implements ReplyChecks {
    final UUID id = UUID.randomUUID();
    final List<Status> results = new ArrayList<>();
    boolean enabled = true, stopped, funded = true, found, outage;
    String account = "77";
    int attempts;
    final ReconcileReplies subject = new ReconcileReplies(
            this,
            () -> new RunPolicy(account, 0, true, stopped, false, 60, 120, 5, 1, 24, 1),
            () -> funded,
            draft -> {
                assertThat(draft.value()).isEqualTo(id);
                if (outage) throw new ServiceUnavailableException("X", null);
                return found;
            },
            Clock.fixed(Instant.EPOCH.plusSeconds(60), ZoneOffset.UTC));

    public CheckPolicy current() {
        return new CheckPolicy(account, 0, enabled, 60, 300, 1, 100);
    }

    public void save(CheckPolicy policy, String actor) {
        throw new UnsupportedOperationException();
    }

    public List<State> pending() {
        return List.of(new State(id.toString(), Instant.EPOCH, attempts, null, Status.WAITING, false));
    }

    public void begin(String draftId, Instant at, boolean automatic) {
        if (automatic) attempts++;
    }

    public void finish(String draftId, Status status) {
        results.add(status);
    }

    @Test
    void obeysCapsButManualLookupIsAlwaysPossibleAfterTheCap() {
        subject.next();
        subject.next();
        assertThat(results).containsExactly(Status.NOT_FOUND);
        found = true;
        assertThat(subject.manual(id)).isEqualTo(Status.FOUND);
        assertThat(attempts).isOne();
    }

    @Test
    void stopsAllRequestsWhenPausedAndNeverChecksAnUnconnectedAccount() {
        enabled = false;
        subject.next();
        enabled = true;
        account = "";
        subject.next();
        account = "77";
        stopped = true;
        subject.next();
        assertThat(subject.manual(id)).isEqualTo(Status.PAUSED);
        stopped = false;
        funded = false;
        subject.next();
        assertThat(subject.manual(id)).isEqualTo(Status.PAUSED);
        assertThat(results).isEmpty();
    }

    @Test
    void recordsAnOutageAsIncompleteAndDoesNotRetryImmediately() {
        outage = true;
        subject.next();
        subject.next();
        assertThat(results).containsExactly(Status.INCOMPLETE);
    }
}
