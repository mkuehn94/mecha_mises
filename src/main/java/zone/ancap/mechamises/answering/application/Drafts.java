package zone.ancap.mechamises.answering.application;

import java.util.Optional;
import zone.ancap.mechamises.answering.domain.Draft;
import zone.ancap.mechamises.answering.domain.DraftId;
import zone.ancap.mechamises.answering.domain.PostId;

/** Port: stores drafts. Saving a draft again updates its status. */
public interface Drafts {

    void save(Draft draft);

    Optional<Draft> find(DraftId id);

    boolean existsFor(PostId mention);
}
