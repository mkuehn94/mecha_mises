package zone.ancap.mechamises.answering.application;

import java.util.List;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import zone.ancap.mechamises.answering.domain.IgnoreReason;
import zone.ancap.mechamises.answering.domain.Question;
import zone.ancap.mechamises.answering.domain.ReplyText;
import zone.ancap.mechamises.answering.domain.Source;
import zone.ancap.mechamises.answering.domain.UnacceptableReplyException;

/** Writes a reply to a question, based on what the literature says. */
public class ReplyComposer {

    private static final Logger log = LoggerFactory.getLogger(ReplyComposer.class);

    private final SearchTermFinder searchTermFinder;
    private final Literature literature;
    private final ReplyWriter writer;

    public ReplyComposer(SearchTermFinder searchTermFinder, Literature literature, ReplyWriter writer) {
        this.searchTermFinder = searchTermFinder;
        this.literature = literature;
        this.writer = writer;
    }

    Composition compose(Question question, int maxLength) {
        String searchTerms = searchTermFinder.searchTermsFor(question);
        List<Source> sources = literature.find(searchTerms, question.language());
        if (sources.isEmpty()) {
            return failed(IgnoreReason.NO_SOURCE_FOUND, "Searched for: " + searchTerms);
        }
        return write(question, sources, maxLength)
                .orElseGet(() -> failed(
                        IgnoreReason.NO_SOURCE_FOUND,
                        "The sources do not answer the question. Searched for: " + searchTerms));
    }

    /** Gives the model one second chance if its first reply breaks a rule. Empty if the model declines to answer. */
    private Optional<Composition> write(Question question, List<Source> sources, int maxLength) {
        return writer.write(question, sources, maxLength).flatMap(text -> {
            try {
                return Optional.of(new Composition.Written(ReplyText.fitting(text, maxLength), sources));
            } catch (UnacceptableReplyException problem) {
                raiseAlarm(problem, text);
                return rewrite(question, sources, maxLength, text, problem.getMessage());
            }
        });
    }

    private Optional<Composition> rewrite(
            Question question, List<Source> sources, int maxLength, String rejectedText, String problem) {
        return writer.rewrite(question, sources, maxLength, rejectedText, problem)
                .map(text -> {
                    try {
                        return new Composition.Written(ReplyText.fitting(text, maxLength), sources);
                    } catch (UnacceptableReplyException secondProblem) {
                        raiseAlarm(secondProblem, text);
                        return failed(IgnoreReason.NO_ACCEPTABLE_REPLY, secondProblem.getMessage());
                    }
                });
    }

    private static void raiseAlarm(UnacceptableReplyException problem, String text) {
        log.error("CRITICAL: the model ignores its system prompt. {}. It wrote: {}", problem.getMessage(), text);
    }

    private static Composition failed(IgnoreReason reason, String detail) {
        return new Composition.Failed(new Rejection(reason, detail));
    }
}
