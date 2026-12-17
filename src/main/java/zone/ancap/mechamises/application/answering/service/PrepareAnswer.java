package zone.ancap.mechamises.application.answering.service;

import zone.ancap.mechamises.application.answering.port.out.ProcessingSteps;
import zone.ancap.mechamises.application.knowledge.service.QueryContext;
import zone.ancap.mechamises.domain.answering.Mention;
import zone.ancap.mechamises.domain.answering.Question;

/** The shared path for real and simulated mentions, stopping before any publication decision. */
public record PrepareAnswer(MentionScreening screening, ReplyComposer composer) {
    Composition prepare(Mention mention, AnsweringSettings settings, ProcessingSteps steps) {
        return ScopedValue.where(QueryContext.MENTION, mention.id().value())
                .call(() -> screenAndAnswer(mention, settings, steps));
    }

    private Composition screenAndAnswer(Mention mention, AnsweringSettings settings, ProcessingSteps steps) {
        var rejection = steps.run("screening", () -> screening.screen(mention, settings));
        if (rejection.isPresent()) {
            return new Composition.Failed(rejection.get());
        }
        Question question = Question.from(mention, settings.triage().mostCharacters());
        return composer.compose(question, settings.maxReplyLength(), steps);
    }
}
