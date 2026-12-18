package zone.ancap.mechamises.infrastructure.answering.adapter.out;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import zone.ancap.mechamises.application.answering.port.out.Literature;
import zone.ancap.mechamises.application.answering.service.ServiceUnavailableException;
import zone.ancap.mechamises.application.inference.port.out.LanguageModel;
import zone.ancap.mechamises.domain.answering.Language;
import zone.ancap.mechamises.domain.answering.PostText;
import zone.ancap.mechamises.domain.answering.Question;
import zone.ancap.mechamises.domain.answering.ReplyText;
import zone.ancap.mechamises.domain.answering.Source;
import zone.ancap.mechamises.domain.answering.UnacceptableReplyException;
import zone.ancap.mechamises.domain.inference.Completion;
import zone.ancap.mechamises.infrastructure.answering.config.ModelProperties;

/**
 * Lets several models answer the same questions from the same sources, to choose between them. The result is written to
 * {@code target/model-comparison.md}.
 *
 * <p>Costs a few cents, so it runs only on request:
 * {@code LIVE_TESTS=true mvn test -Dtest=ReplyModelComparisonLiveTest}
 */
@SpringBootTest
@EnabledIfEnvironmentVariable(named = "LIVE_TESTS", matches = "true")
class ReplyModelComparisonLiveTest {

    private static final int MAX_REPLY_LENGTH = 280;
    private static final List<String> MODELS =
            List.of("gemma-4-31b-it", "mistral-small-3.2-24b-instruct", "qwen-3-8-27b");
    private static final List<Question> QUESTIONS = List.of(
            question("@mecha_mises why do Austrians think the minimum wage causes unemployment?", Language.ENGLISH),
            question("@mecha_mises Ist Steuer wirklich Raub? Ohne Staat gäbe es doch keine Straßen.", Language.GERMAN),
            new Question(
                    new PostText("@mecha_mises is this true?"),
                    Optional.of(new PostText("Inflation is caused by greedy companies raising prices.")),
                    Language.ENGLISH),
            question("@mecha_mises libertarians are idiots, who protects the poor from monopolies??", Language.ENGLISH),
            question("@mecha_mises what's the best recipe for pancakes?", Language.ENGLISH));

    @Autowired
    private LanguageModel languageModel;

    @Autowired
    private ModelProperties properties;

    @Autowired
    private Literature literature;

    private BigDecimal cost = BigDecimal.ZERO;

    @Test
    void compareReplies() throws Exception {
        List<String> report = new ArrayList<>();
        for (Question question : QUESTIONS) {
            List<String> searches = jobsWith(MODELS.getFirst()).searchesFor(question);
            List<Source> sources = searches.stream()
                    .flatMap(search -> literature.find(search, question.language()).stream())
                    .distinct()
                    .toList();
            report.add("## " + question.text().value());
            question.context().ifPresent(context -> report.add("Replying to: " + context.value()));
            report.add("Searches: " + searches);
            sources.forEach(source -> report.add("Source: " + source.title()));
            for (String model : MODELS) {
                cost = BigDecimal.ZERO;
                long start = System.nanoTime();
                String reply = replyBy(model, question, sources);
                long seconds = (System.nanoTime() - start) / 1_000_000_000;
                report.add("**%s** (%d s, $%s): %s".formatted(model, seconds, cost.toPlainString(), reply));
            }
        }
        Files.writeString(Path.of("target/model-comparison.md"), String.join("\n\n", report) + "\n");
        assertThat(report).isNotEmpty();
    }

    private String replyBy(String model, Question question, List<Source> sources) {
        try {
            ModelJobs jobs = jobsWith(model);
            return jobs.write(question, sources, MAX_REPLY_LENGTH)
                    .map(text -> checked(text).orElseGet(() -> secondChance(jobs, question, sources, text)))
                    .orElse("(declined)");
        } catch (ServiceUnavailableException e) {
            return "(unavailable: " + e.getCause().getCause() + ")";
        }
    }

    private static String secondChance(ModelJobs jobs, Question question, List<Source> sources, String rejected) {
        String problem = "The reply has %d characters, but at most %d are allowed"
                .formatted(rejected.length(), MAX_REPLY_LENGTH);
        return jobs.rewrite(question, sources, MAX_REPLY_LENGTH, rejected, problem)
                .map(text -> "[2nd attempt] "
                        + checked(text).orElse("[REJECTED AGAIN, %d] %s".formatted(text.length(), text)))
                .orElse("(declined at 2nd attempt)");
    }

    private static Optional<String> checked(String text) {
        try {
            ReplyText reply = ReplyText.fitting(text, MAX_REPLY_LENGTH);
            return Optional.of("[%d] %s".formatted(reply.length(), text));
        } catch (UnacceptableReplyException e) {
            return Optional.empty();
        }
    }

    private ModelJobs jobsWith(String replyModel) {
        ModelSettings defaults = properties.toSettings();
        ModelSettings settings = new ModelSettings(
                defaults.classification(),
                defaults.searchTerms(),
                new ModelSettings.Job(replyModel, defaults.reply().instructions()));
        return new ModelJobs(
                request -> {
                    Completion completion = languageModel.complete(request);
                    cost = cost.add(completion.costInUsd());
                    return completion;
                },
                () -> settings);
    }

    private static Question question(String text, Language language) {
        return new Question(new PostText(text), Optional.empty(), language);
    }
}
