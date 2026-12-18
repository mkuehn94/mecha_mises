package zone.ancap.mechamises.application.answering.service;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import zone.ancap.mechamises.application.answering.port.out.Literature;
import zone.ancap.mechamises.application.answering.port.out.ProcessingSteps;
import zone.ancap.mechamises.application.answering.port.out.ReplyWriter;
import zone.ancap.mechamises.application.answering.port.out.SearchTermFinder;
import zone.ancap.mechamises.domain.answering.IgnoreReason;
import zone.ancap.mechamises.domain.answering.Language;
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
        List<String> searches = steps.run("search_terms", () -> searchTermFinder.searchesFor(question));
        List<Source> sources = steps.run("wiki", () -> findSources(searches, question.language()));
        String searchTerms = String.join(" / ", searches);
        if (sources.isEmpty()) {
            return failed(IgnoreReason.NO_SOURCE_FOUND, "Searched for: " + searchTerms);
        }
        return write(question, sources, maxLength, steps)
                .orElseGet(() -> failed(
                        IgnoreReason.NO_SOURCE_FOUND,
                        "The sources do not answer the question. Searched for: " + searchTerms));
    }

    /**
     * A passage that several searches find is used once. If the literature becomes unavailable in between, the passages
     * found so far have to do.
     */
    private List<Source> findSources(List<String> searches, Language language) {
        Set<Source> found = new LinkedHashSet<>();
        for (String search : searches) {
            try {
                found.addAll(literature.find(search, language));
            } catch (ServiceUnavailableException outage) {
                if (found.isEmpty()) {
                    throw outage;
                }
                log.log(System.Logger.Level.WARNING, "Continuing with fewer sources: {0}", outage.getMessage());
                break;
            }
        }
        return List.copyOf(found);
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
