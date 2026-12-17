package zone.ancap.mechamises.application.answering.service;

import java.util.List;
import java.util.Optional;
import zone.ancap.mechamises.application.answering.port.out.Literature;
import zone.ancap.mechamises.application.answering.port.out.ProcessingSteps;
import zone.ancap.mechamises.application.answering.port.out.ReplyWriter;
import zone.ancap.mechamises.application.answering.port.out.SearchTermFinder;
import zone.ancap.mechamises.domain.answering.IgnoreReason;
import zone.ancap.mechamises.domain.answering.Question;
import zone.ancap.mechamises.domain.answering.ReplyText;
import zone.ancap.mechamises.domain.answering.Source;
import zone.ancap.mechamises.domain.answering.UnacceptableReplyException;

/** Writes a reply to a question, based on what the literature says. */
public class ReplyComposer {

    private static final System.Logger log = System.getLogger(ReplyComposer.class.getName());

    private final SearchTermFinder searchTermFinder;
    private final Literature literature;
    private final ReplyWriter writer;

    public ReplyComposer(SearchTermFinder searchTermFinder, Literature literature, ReplyWriter writer) {
        this.searchTermFinder = searchTermFinder;
        this.literature = literature;
        this.writer = writer;
    }

    Composition compose(Question question, int maxLength, ProcessingSteps steps) {
        String searchTerms = steps.run("search_terms", () -> searchTermFinder.searchTermsFor(question));
        List<Source> sources = steps.run("wiki", () -> literature.find(searchTerms, question.language()));
        if (sources.isEmpty()) {
            return failed(IgnoreReason.NO_SOURCE_FOUND, "Searched for: " + searchTerms);
        }
        return write(question, sources, maxLength, steps)
                .orElseGet(() -> failed(
                        IgnoreReason.NO_SOURCE_FOUND,
                        "The sources do not answer the question. Searched for: " + searchTerms));
    }

    /** Gives the model one second chance if its first reply breaks a rule. Empty if the model declines to answer. */
    private Optional<Composition> write(Question question, List<Source> sources, int maxLength, ProcessingSteps steps) {
        return steps.run("reply", () -> writer.write(question, sources, maxLength))
                .flatMap(text -> {
                    try {
                        return Optional.of(new Composition.Written(
                                steps.run("validation", () -> ReplyText.fitting(text, maxLength)), sources));
                    } catch (UnacceptableReplyException problem) {
                        raiseAlarm(problem, text);
                        return rewrite(question, sources, maxLength, text, problem.getMessage(), steps);
                    }
                });
    }

    private Optional<Composition> rewrite(
            Question question,
            List<Source> sources,
            int maxLength,
            String rejectedText,
            String problem,
            ProcessingSteps steps) {
        return steps.run("rewrite", () -> writer.rewrite(question, sources, maxLength, rejectedText, problem))
                .map(text -> {
                    try {
                        return new Composition.Written(
                                steps.run("validation", () -> ReplyText.fitting(text, maxLength)), sources);
                    } catch (UnacceptableReplyException secondProblem) {
                        raiseAlarm(secondProblem, text);
                        return failed(IgnoreReason.NO_ACCEPTABLE_REPLY, secondProblem.getMessage());
                    }
                });
    }

    private static void raiseAlarm(UnacceptableReplyException problem, String text) {
        log.log(
                System.Logger.Level.ERROR,
                "CRITICAL: the model ignores its system prompt. {0}. It wrote: {1}",
                problem.getMessage(),
                text);
    }

    private static Composition failed(IgnoreReason reason, String detail) {
        return new Composition.Failed(new Rejection(reason, detail));
    }
}
