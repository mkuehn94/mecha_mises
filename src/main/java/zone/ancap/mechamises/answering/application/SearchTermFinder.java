package zone.ancap.mechamises.answering.application;

import zone.ancap.mechamises.answering.domain.Question;

/** Port: turns a question into the words to look up in the literature. */
public interface SearchTermFinder {

    String searchTermsFor(Question question);
}
