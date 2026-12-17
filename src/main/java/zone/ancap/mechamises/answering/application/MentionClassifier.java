package zone.ancap.mechamises.answering.application;

import zone.ancap.mechamises.answering.domain.Question;

/** Port: takes a closer look at a mention that simple rules could not judge. */
public interface MentionClassifier {

    boolean isSerious(Question opening);
}
