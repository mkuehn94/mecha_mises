package zone.ancap.mechamises.answering.application;

import java.util.List;
import java.util.Optional;
import zone.ancap.mechamises.answering.domain.Question;
import zone.ancap.mechamises.answering.domain.Source;

/**
 * Port: writes the text of a reply, based on the given sources.
 *
 * <p>Both methods return nothing if the sources do not answer the question.
 */
public interface ReplyWriter {

    Optional<String> write(Question question, List<Source> sources, int maxLength);

    /** Writes the reply again after {@code rejectedText} broke a rule; {@code problem} says which one. */
    Optional<String> rewrite(
            Question question, List<Source> sources, int maxLength, String rejectedText, String problem);
}
