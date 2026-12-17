package zone.ancap.mechamises.answering.application;

import java.util.List;
import zone.ancap.mechamises.answering.domain.Question;
import zone.ancap.mechamises.answering.domain.Source;

/** Port: writes the text of a reply, based on the given sources. */
public interface ReplyWriter {

    String write(Question question, List<Source> sources, int maxLength);

    /** Writes the reply again after {@code rejectedText} broke a rule; {@code problem} says which one. */
    String rewrite(Question question, List<Source> sources, int maxLength, String rejectedText, String problem);
}
