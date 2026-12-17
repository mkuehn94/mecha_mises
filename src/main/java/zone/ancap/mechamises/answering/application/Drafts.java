package zone.ancap.mechamises.answering.application;

import java.util.List;
import java.util.Optional;
import zone.ancap.mechamises.answering.domain.Draft;
import zone.ancap.mechamises.answering.domain.DraftId;
import zone.ancap.mechamises.answering.domain.PostId;

/** Port: stores drafts. Saving a draft again updates its status. */
public interface Drafts {

    void save(Draft draft);

    Optional<Draft> find(DraftId id);

    /** Returns the drafts that are pending or approved but not posted, oldest first. */
    List<Draft> open();

    /** Returns the drafts that are posted, denied or expired, most recently finished first. */
    List<Draft> finished(int most);

    boolean existsFor(PostId mention);
}
