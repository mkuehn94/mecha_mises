package zone.ancap.mechamises.infrastructure.answering.adapter.out;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import zone.ancap.mechamises.application.answering.port.out.MentionClassifier;
import zone.ancap.mechamises.application.answering.port.out.ReplyWriter;
import zone.ancap.mechamises.application.answering.port.out.SearchTermFinder;
import zone.ancap.mechamises.application.answering.service.ServiceUnavailableException;
import zone.ancap.mechamises.application.inference.port.out.LanguageModel;
import zone.ancap.mechamises.application.inference.service.ModelUnavailableException;
import zone.ancap.mechamises.application.knowledge.service.QueryContext;
import zone.ancap.mechamises.domain.answering.Question;
import zone.ancap.mechamises.domain.answering.Source;
import zone.ancap.mechamises.domain.inference.ModelRequest;
import zone.ancap.mechamises.domain.inference.Purpose;

/** Lets language models do the three jobs that need one: classifying, finding search terms and writing replies. */
public class ModelJobs implements MentionClassifier, SearchTermFinder, ReplyWriter {

    /** The word the prompts ask for when a post is not serious or the sources do not answer the question. */
    private static final String DECLINED = "IGNORE";

    /** Enough for a short answer by a model that thinks before it speaks. Some think for more than 2000 tokens. */
    private static final int MAX_OUTPUT_TOKENS = 4000;

    private final LanguageModel model;
    private final ModelSettings.Provider settings;

    public ModelJobs(LanguageModel model, ModelSettings.Provider settings) {
        this.model = model;
        this.settings = settings;
    }

    @Override
    public boolean isSerious(Question opening) {
        return !isDeclined(ask(Purpose.CLASSIFICATION, settings.current().classification(), ModelInput.about(opening)));
    }

    @Override
    public String searchTermsFor(Question question) {
        ModelInput input = ModelInput.about(question).withLanguage(question.language());
        return ask(Purpose.SEARCH_TERMS, settings.current().searchTerms(), input);
    }

    @Override
    public Optional<String> write(Question question, List<Source> sources, int maxLength) {
        return reply(replyInput(question, sources, maxLength));
    }

    @Override
    public Optional<String> rewrite(
            Question question, List<Source> sources, int maxLength, String rejectedText, String problem) {
        return reply(replyInput(question, sources, maxLength).withRejectedReply(rejectedText, problem));
    }

    private static ModelInput replyInput(Question question, List<Source> sources, int maxLength) {
        return ModelInput.about(question)
                .withLanguage(question.language())
                .withSources(sources)
                .withMaxLength(maxLength);
    }

    private Optional<String> reply(ModelInput input) {
        return Optional.of(ask(Purpose.REPLY, settings.current().reply(), input))
                .filter(text -> !isDeclined(text));
    }

    private static boolean isDeclined(String answer) {
        return answer.toUpperCase(Locale.ROOT).startsWith(DECLINED);
    }

    private String ask(Purpose purpose, ModelSettings.Job job, ModelInput input) {
        ModelRequest request =
                new ModelRequest(purpose, job.model(), job.instructions(), input.toString(), MAX_OUTPUT_TOKENS);
        try {
            return ScopedValue.where(QueryContext.MODEL, job.model())
                    .call(() -> model.complete(request).text().strip());
        } catch (ModelUnavailableException e) {
            throw new ServiceUnavailableException(
                    "language model (" + purpose + ") · " + job.model() + " · " + e.getMessage(), e);
        }
    }
}
