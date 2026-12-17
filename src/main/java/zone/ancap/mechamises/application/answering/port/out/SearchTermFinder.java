package zone.ancap.mechamises.application.answering.port.out;

import zone.ancap.mechamises.domain.answering.Question;

/** Port: turns a question into the words to look up in the literature. */
public interface SearchTermFinder {

    String searchTermsFor(Question question);
}
