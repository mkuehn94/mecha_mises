package zone.ancap.mechamises.application.answering.service;

import java.time.Clock;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import zone.ancap.mechamises.application.answering.port.out.Drafts;
import zone.ancap.mechamises.application.answering.port.out.FailedTries;
import zone.ancap.mechamises.application.answering.port.out.IgnoredMentions;
import zone.ancap.mechamises.application.answering.port.out.ProcessingSteps;
import zone.ancap.mechamises.application.knowledge.service.QueryContext;
import zone.ancap.mechamises.domain.answering.Draft;
import zone.ancap.mechamises.domain.answering.DraftId;
import zone.ancap.mechamises.domain.answering.IgnoreReason;
import zone.ancap.mechamises.domain.answering.IgnoredMention;
import zone.ancap.mechamises.domain.answering.Mention;
import zone.ancap.mechamises.domain.answering.PostId;
import zone.ancap.mechamises.domain.answering.Question;
import zone.ancap.mechamises.domain.answering.ReplyText;
import zone.ancap.mechamises.domain.answering.Source;

/**
 * Use case: a mention came in. It ends either as a draft awaiting review or as an ignored mention with a reason.
 *
 * <p>If something fails, the exception is passed on and the mention can be handled again later. After too many failed
 * tries it is ignored, so that it does not hold up the others.
 */
public class HandleMention {

    private static final System.Logger log = System.getLogger(HandleMention.class.getName());

    private final MentionScreening screening;
    private final ReplyComposer composer;
    private final Drafts drafts;
    private final IgnoredMentions ignoredMentions;
    private final FailedTries failedTries;
    private final AnsweringSettings.Provider settings;
    private final Clock clock;

    public HandleMention(
            MentionScreening screening,
            ReplyComposer composer,
            Drafts drafts,
            IgnoredMentions ignoredMentions,
            FailedTries failedTries,
            AnsweringSettings.Provider settings,
            Clock clock) {
        this(screening, composer, drafts, ignoredMentions, failedTries, settings, clock, ProcessingSteps.SILENT);
    }

    private final ProcessingSteps steps;

    public HandleMention(
            MentionScreening screening,
            ReplyComposer composer,
            Drafts drafts,
            IgnoredMentions ignoredMentions,
            FailedTries failedTries,
            AnsweringSettings.Provider settings,
            Clock clock,
            ProcessingSteps steps) {
        this.steps = steps;
        this.screening = screening;
        this.composer = composer;
        this.drafts = drafts;
        this.ignoredMentions = ignoredMentions;
        this.failedTries = failedTries;
        this.settings = settings;
        this.clock = clock;
    }

    public void handle(Mention mention) {
        if (isAlreadyHandled(mention.id())) {
            return;
        }
        AnsweringSettings current = settings.current();
        try {
            ScopedValue.where(QueryContext.MENTION, mention.id().value()).run(() -> screenAndAnswer(mention, current));
        } catch (RuntimeException e) {
            giveUpAfterTooManyTries(mention, current.mostTries(), e);
            throw e;
        }
    }

    private void screenAndAnswer(Mention mention, AnsweringSettings current) {
        Optional<Rejection> rejection = steps.run("screening", () -> screening.screen(mention, current));
        if (rejection.isPresent()) {
            ignore(mention, rejection.get());
        } else {
            answer(mention, current);
        }
    }

    private void giveUpAfterTooManyTries(Mention mention, int mostTries, RuntimeException problem) {
        int tries = failedTries.add(mention.id());
        if (tries >= mostTries) {
            String detail = "Failed %d times. The last problem: %s".formatted(tries, problem.getMessage());
            ignore(mention, new Rejection(IgnoreReason.GAVE_UP, detail));
        }
    }

    private boolean isAlreadyHandled(PostId mention) {
        return drafts.existsFor(mention) || ignoredMentions.contains(mention);
    }

    private void answer(Mention mention, AnsweringSettings current) {
        Question question = Question.from(mention, current.triage().mostCharacters());
        switch (composer.compose(question, current.maxReplyLength(), steps)) {
            case Composition.Written(ReplyText text, List<Source> sources) -> saveDraft(mention, text, sources);
            case Composition.Failed(Rejection rejection) -> ignore(mention, rejection);
        }
    }

    private void saveDraft(Mention mention, ReplyText text, List<Source> sources) {
        drafts.save(Draft.write(new DraftId(UUID.randomUUID()), mention.id(), text, sources, clock.instant()));
    }

    private void ignore(Mention mention, Rejection rejection) {
        log.log(
                System.Logger.Level.INFO,
                "Ignored mention {0}: {1} ({2})",
                mention.id().value(),
                rejection.reason(),
                rejection.detail());
        ignoredMentions.save(new IgnoredMention(
                mention.id(), mention.author(), rejection.reason(), rejection.detail(), clock.instant()));
    }
}
