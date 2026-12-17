package zone.ancap.mechamises.application.answering.port.out;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import zone.ancap.mechamises.domain.answering.Draft;
import zone.ancap.mechamises.domain.answering.DraftId;
import zone.ancap.mechamises.domain.answering.Operator;
import zone.ancap.mechamises.domain.answering.PostId;

/** Port: stores drafts. Saving a draft again updates its status. */
public interface Drafts {

    void save(Draft draft);

    /** Claims a send attempt before contacting X. A duplicate request cannot send again. */
    boolean claim(UUID requestId, Draft draft, Operator operator, boolean retry);

    Optional<Draft> find(DraftId id);

    /** Returns the drafts that are pending or approved but not posted, oldest first. */
    List<Draft> open();

    /** Returns the drafts that are posted, denied or expired, most recently finished first. */
    List<Draft> finished(int most);

    boolean existsFor(PostId mention);
}
