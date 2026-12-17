package zone.ancap.mechamises.application.answering.port.out;

import java.util.List;
import java.util.Optional;
import zone.ancap.mechamises.domain.answering.Question;
import zone.ancap.mechamises.domain.answering.Source;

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
