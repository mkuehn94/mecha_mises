package zone.ancap.mechamises.application.answering.port.out;

import java.time.Instant;
import java.util.List;
import zone.ancap.mechamises.domain.answering.CheckPolicy;

public interface ReplyChecks {
    enum Status {
        WAITING,
        RUNNING,
        FOUND,
        NOT_FOUND,
        INCOMPLETE,
        PAUSED
    }

    record State(String draftId, Instant startedAt, int attempts, Instant lastCheck, Status status, boolean paging) {}

    CheckPolicy current();

    void save(CheckPolicy policy, String actor);

    List<State> pending();

    void begin(String draftId, Instant now, boolean automatic);

    void finish(String draftId, Status status);
}
