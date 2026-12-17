package zone.ancap.mechamises.answering.application;

import java.util.List;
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
        return write(question, sources, maxLength);
    }

    /** Gives the model one second chance if its first reply breaks a rule. */
    private Composition write(Question question, List<Source> sources, int maxLength) {
        String firstText = writer.write(question, sources, maxLength);
        try {
            return new Composition.Written(ReplyText.fitting(firstText, maxLength));
        } catch (UnacceptableReplyException problem) {
            raiseAlarm(problem, firstText);
            return rewrite(question, sources, maxLength, firstText, problem.getMessage());
        }
    }

    private Composition rewrite(
            Question question, List<Source> sources, int maxLength, String rejectedText, String problem) {
        String secondText = writer.rewrite(question, sources, maxLength, rejectedText, problem);
        try {
            return new Composition.Written(ReplyText.fitting(secondText, maxLength));
        } catch (UnacceptableReplyException secondProblem) {
            raiseAlarm(secondProblem, secondText);
            return failed(IgnoreReason.NO_ACCEPTABLE_REPLY, secondProblem.getMessage());
        }
    }

    private static void raiseAlarm(UnacceptableReplyException problem, String text) {
        log.error("CRITICAL: the model ignores its system prompt. {}. It wrote: {}", problem.getMessage(), text);
    }

    private static Composition failed(IgnoreReason reason, String detail) {
        return new Composition.Failed(new Rejection(reason, detail));
    }
}
