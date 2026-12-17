package zone.ancap.mechamises.application.answering.service;

import java.time.Clock;
import java.util.EnumSet;
import java.util.List;
import java.util.UUID;
import java.util.function.BiConsumer;
import zone.ancap.mechamises.application.answering.port.out.Drafts;
import zone.ancap.mechamises.application.answering.port.out.FailedTries;
import zone.ancap.mechamises.application.answering.port.out.IgnoredMentions;
import zone.ancap.mechamises.application.answering.port.out.Literature;
import zone.ancap.mechamises.application.answering.port.out.ProcessingSteps;
import zone.ancap.mechamises.domain.answering.Draft;
import zone.ancap.mechamises.domain.answering.DraftId;
import zone.ancap.mechamises.domain.answering.IgnoreReason;
import zone.ancap.mechamises.domain.answering.IgnoredMention;
import zone.ancap.mechamises.domain.answering.Language;
import zone.ancap.mechamises.domain.answering.Mention;
import zone.ancap.mechamises.domain.answering.PostId;
import zone.ancap.mechamises.domain.answering.ReplyText;
import zone.ancap.mechamises.domain.answering.Source;

/**
 * Use case: a mention came in. It ends either as a draft awaiting review or as an ignored mention with a reason.
 *
 * <p>If something fails, the exception is passed on and the mention can be handled again later. After too many failed
 * tries it is ignored, so that it does not hold up the others.
 */
public class HandleMention implements BiConsumer<Mention, EnumSet<Language>> {

    private static final System.Logger log = System.getLogger(HandleMention.class.getName());

    private final PrepareAnswer answers;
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
        this.answers = new PrepareAnswer(screening, composer);
        this.drafts = drafts;
        this.ignoredMentions = ignoredMentions;
        this.failedTries = failedTries;
        this.settings = settings;
        this.clock = clock;
    }

    /** Re-check an existing mention without enqueueing, persisting or publishing the proposed answer. */
    public Draft propose(Mention mention) {
        return switch (answers.prepare(mention, settings.current(), steps)) {
            case Composition.Written(var text, var sources) ->
                Draft.write(new DraftId(UUID.randomUUID()), mention.id(), text, sources, clock.instant());
            case Composition.Failed(var rejection) ->
                throw new java.util.ConcurrentModificationException(
                        rejection.reason() == IgnoreReason.LIMIT_REACHED
                                ? rejection.detail()
                                : rejection.reason().name());
        };
    }

    public void handle(Mention mention) {
        accept(mention, EnumSet.allOf(Language.class));
    }

    @Override
    public void accept(Mention mention, EnumSet<Language> available) {
        if (isAlreadyHandled(mention.id())) {
            return;
        }
        if (!available.contains(mention.language())) {
            deferWiki(mention);
            return;
        }
        AnsweringSettings current = settings.current();
        try {
            switch (answers.prepare(mention, current, steps)) {
                case Composition.Written(ReplyText text, List<Source> sources) -> saveDraft(mention, text, sources);
                case Composition.Failed(Rejection rejection) -> {
                    if (rejection.reason() == IgnoreReason.LIMIT_REACHED)
                        failedTries.defer(mention.id(), rejection.detail());
                    else ignore(mention, rejection);
                }
            }
        } catch (Literature.Outage outage) {
            available.remove(mention.language());
            deferWiki(mention);
        } catch (RuntimeException e) {
            giveUpAfterTooManyTries(mention, current.mostTries(), e);
            throw e;
        }
    }

    private void deferWiki(Mention mention) {
        failedTries.defer(mention.id(), "WIKI_UNAVAILABLE_" + mention.language());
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
