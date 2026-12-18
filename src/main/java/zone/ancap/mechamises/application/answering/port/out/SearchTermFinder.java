package zone.ancap.mechamises.application.answering.port.out;

import java.util.List;
import zone.ancap.mechamises.domain.answering.Question;

/** Port: turns a question into searches of the literature. */
public interface SearchTermFinder {

    /** Returns one search for a simple question and several for a post that asks about several things. */
    List<String> searchesFor(Question question);
}
