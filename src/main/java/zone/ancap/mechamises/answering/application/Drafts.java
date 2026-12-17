package zone.ancap.mechamises.answering.application;

import zone.ancap.mechamises.answering.domain.Draft;
import zone.ancap.mechamises.answering.domain.PostId;

/** Port: stores drafts. */
public interface Drafts {

    void save(Draft draft);

    boolean existsFor(PostId mention);
}
