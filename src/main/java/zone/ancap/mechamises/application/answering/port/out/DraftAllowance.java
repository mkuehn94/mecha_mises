package zone.ancap.mechamises.application.answering.port.out;

import java.util.Optional;
import zone.ancap.mechamises.domain.answering.AuthorId;

/** Port: tells whether the operator's limits and budgets leave room for another draft. */
public interface DraftAllowance {

    /** Returns the name of the limit that forbids a draft for this author, or nothing if one may be written. */
    Optional<String> limitReachedFor(AuthorId author);
}
