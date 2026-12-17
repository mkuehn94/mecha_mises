package zone.ancap.mechamises.application.answering.port.out;

import zone.ancap.mechamises.domain.answering.Question;

/** Port: takes a closer look at a mention that simple rules could not judge. */
public interface MentionClassifier {

    boolean isSerious(Question opening);
}
